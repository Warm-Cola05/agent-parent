package com.szb.agent.admin.engine;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.szb.agent.admin.domain.*;
import com.szb.agent.admin.mapper.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.expression.Expression;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 智能体有向图状态机执行引擎
 * 负责驱动节点调度、大模型交互、状态快照 (Checkpoint) 落盘与 SpEL 动态边线路由
 */
@Component
@Slf4j
public class AiGraphEngine {

    @Resource
    private AiGraphExecutionMapper executionMapper;

    @Resource
    private AiGraphCheckpointMapper checkpointMapper;

    @Resource
    private AiGraphNodeMapper nodeMapper;

    @Resource
    private AiGraphEdgeMapper edgeMapper;

    @Resource
    private AiChatRoleMapper chatRoleMapper;

    @Resource(name = "dashScopeChatModel")
    private Optional<ChatModel> chatModel;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.ai.tool.resolution.ToolCallbackResolver toolCallbackResolver;

    @Resource
    private ObjectMapper objectMapper;

    private final ExpressionParser spelParser = new SpelExpressionParser();

    /**
     * 单步执行驱动（支持从 status=0 运行态推进，或从 status=1 人工审批挂起态唤醒恢复）
     * @param executionId 执行实例 ID
     * @return 驱动后的最新执行实例
     */
    @Transactional(rollbackFor = Exception.class)
    public AiGraphExecution executeStep(Long executionId) {
        AiGraphExecution execution = executionMapper.selectById(executionId);
        if (execution == null) {
            throw new IllegalArgumentException("工作流执行实例不存在: " + executionId);
        }
        // 支持 0(运行中) 与 1(等待人工审批唤醒) 状态执行；若已处于 2(已完成) 或 3(失败) 则跳过
        if (execution.getStatus() == null || (execution.getStatus() != 0 && execution.getStatus() != 1)) {
            log.info("[GraphEngine] 实例已处于终态，跳过执行: id={}, status={}", executionId, execution.getStatus());
            return execution;
        }
        if (execution.getStatus() == 1) {
            log.info("[GraphEngine] 实例从人工审批挂起状态(status=1)唤醒恢复执行: id={}", executionId);
            execution.setStatus(0);
        }

        String currentCode = execution.getCurrentNodeCode();
        Long graphId = execution.getGraphId();

        // 1. 如果当前代码为 START，先自动寻找 START 后的第一个节点
        if ("START".equalsIgnoreCase(currentCode)) {
            List<AiGraphEdge> startEdges = edgeMapper.selectListByGraphId(graphId).stream()
                    .filter(e -> "START".equalsIgnoreCase(e.getFromNodeCode()))
                    .toList();
            if (CollUtil.isEmpty(startEdges)) {
                log.error("[GraphEngine] 工作流缺少从 START 出发的有效连线: graphId={}", graphId);
                execution.setStatus(3); // 失败
                executionMapper.updateById(execution);
                return execution;
            }
            currentCode = startEdges.get(0).getToNodeCode();
            execution.setCurrentNodeCode(currentCode);
        }

        // 2. 找到当前活跃节点
        final String targetNodeCode = currentCode;
        List<AiGraphNode> allNodes = nodeMapper.selectListByGraphId(graphId);
        AiGraphNode currentNode = allNodes.stream()
                .filter(n -> targetNodeCode.equalsIgnoreCase(n.getNodeCode()))
                .findFirst()
                .orElse(null);

        if (currentNode == null) {
            log.error("[GraphEngine] 未找到当前节点配置: graphId={}, nodeCode={}", graphId, targetNodeCode);
            execution.setStatus(3); // 失败
            executionMapper.updateById(execution);
            return execution;
        }

        log.info("[GraphEngine] 调度节点开始执行: executionId={}, nodeCode={}, type={}",
                executionId, currentNode.getNodeCode(), currentNode.getType());

        // 3. 读取当前工作区上下文 (JSON -> Map)
        Map<String, Object> workspace = parseJsonToMap(execution.getStateData());

        // 4. 执行节点业务逻辑
        Map<String, Object> stepOutput = doExecuteNode(currentNode, workspace);
        // 将节点产出合并回工作区
        workspace.putAll(stepOutput);
        workspace.put("_lastNode", currentNode.getNodeCode());

        String updatedStateJson = mapToJson(workspace);

        // 5. 🛡️ 持久化工作区步骤快照 (Checkpoint)
        AiGraphCheckpoint checkpoint = AiGraphCheckpoint.builder()
                .executionId(executionId)
                .nodeCode(currentNode.getNodeCode())
                .stateSnapshot(updatedStateJson)
                .creator(String.valueOf(execution.getUserId()))
                .createTime(LocalDateTime.now())
                .build();
        checkpointMapper.insert(checkpoint);
        log.info("[GraphEngine] 步骤检查点快照落盘成功: checkpointId={}", checkpoint.getId());

        // 6. 🛡️ 计算下一目标流向节点 (评估连线与 SpEL 表达式)
        List<AiGraphEdge> edges = edgeMapper.selectListByGraphId(graphId);
        String nextNodeCode = evaluateNextNode(edges, currentNode.getNodeCode(), workspace);

        log.info("[GraphEngine] 节点流转决策: {} -> {}", currentNode.getNodeCode(), nextNodeCode);

        // 7. 更新执行实例状态与工作区
        execution.setStateData(updatedStateJson);

        // 检查节点配置中是否显式声明了 pauseForHuman: true (人机协同审批断点)
        Map<String, Object> nodeConfig = parseJsonToMap(currentNode.getConfigData());
        boolean pauseForHuman = Boolean.TRUE.equals(nodeConfig.get("pauseForHuman"));

        if ("END".equalsIgnoreCase(nextNodeCode)) {
            execution.setCurrentNodeCode("END");
            execution.setStatus(2); // 2: 成功结束
            log.info("[GraphEngine] 工作流已到达终态 END: executionId={}", executionId);
        } else if ("PAUSED".equalsIgnoreCase(nextNodeCode)) {
            execution.setCurrentNodeCode(currentNode.getNodeCode());
            execution.setStatus(1); // 1: 等待人工审批/挂起
            log.info("[GraphEngine] 工作流命中审批挂起边: executionId={}", executionId);
        } else if (pauseForHuman) {
            execution.setCurrentNodeCode(nextNodeCode);
            execution.setStatus(1); // 1: 节点触发人工审批挂起，下一跳已指向 nextNodeCode，待 step 唤醒后直接执行下一跳
            log.info("[GraphEngine] 节点 [{}] 触发 pauseForHuman 人工审批挂起，下一跳节点: {}", currentNode.getNodeCode(), nextNodeCode);
        } else {
            execution.setCurrentNodeCode(nextNodeCode);
        }

        executionMapper.updateById(execution);
        return execution;
    }

    /**
     * 自动循环运行至终态或挂起 (防止死循环设置最大步数保护)
     */
    public AiGraphExecution runUntilEndOrPause(Long executionId, int maxSteps) {
        int steps = 0;
        AiGraphExecution execution = executionMapper.selectById(executionId);
        while (execution != null && execution.getStatus() == 0 && steps < maxSteps) {
            execution = executeStep(executionId);
            steps++;
        }
        if (steps >= maxSteps && execution != null && execution.getStatus() == 0) {
            log.warn("[GraphEngine] 工作流达到最大步数阈值熔断: executionId={}, steps={}", executionId, steps);
            execution.setStatus(3); // 熔断失败
            executionMapper.updateById(execution);
        }
        return execution;
    }

    /**
     * 执行具体节点业务（支持 AGENT/LLM、TOOL、ROUTER/CONDITION、CODE 节点）
     */
    private Map<String, Object> doExecuteNode(AiGraphNode node, Map<String, Object> workspace) {
        Map<String, Object> output = new HashMap<>();
        String nodeType = StrUtil.blankToDefault(node.getType(), "CODE").toUpperCase();
        Map<String, Object> nodeConfig = parseJsonToMap(node.getConfigData());
        String customOutputKey = nodeConfig.get("outputKey") != null ? String.valueOf(nodeConfig.get("outputKey")) : null;

        if (("AGENT".equals(nodeType) || "LLM".equals(nodeType)) && node.getRoleId() != null) {
            AiChatRole role = chatRoleMapper != null ? chatRoleMapper.selectById(node.getRoleId()) : null;
            if (role != null) {
                String systemPrompt = StrUtil.blankToDefault(role.getSystemMessage(), "你是一名业务助理");
                String userContent = "【当前共享工作区数据】\n" + mapToJson(workspace) + "\n\n请根据你的专业职责处理并输出核心结论。";

                String replyText;
                if (chatModel != null && chatModel.isPresent()) {
                    try {
                        Prompt prompt = new Prompt(List.of(
                                new SystemMessage(systemPrompt),
                                new UserMessage(userContent)
                        ));
                        replyText = chatModel.get().call(prompt).getResult().getOutput().getText();
                    } catch (Exception e) {
                        log.warn("[GraphEngine] 调度大模型异常，进入兜底模拟结果: {}", e.getMessage());
                        replyText = "【模拟执行结果】角色 [" + role.getName() + "] 成功分析并处理了工作区数据。";
                    }
                } else {
                    replyText = "【本地离线模拟】角色 [" + role.getName() + "] 已经就绪并完成处理。";
                }
                output.put(StrUtil.blankToDefault(customOutputKey, node.getNodeCode() + "_result"), replyText);
            }
        } else if ("TOOL".equals(nodeType)) {
            String toolName = nodeConfig.get("toolName") != null ? String.valueOf(nodeConfig.get("toolName")) : node.getNodeCode();
            String toolInput = nodeConfig.get("toolInput") != null ? String.valueOf(nodeConfig.get("toolInput")) : mapToJson(workspace);
            String toolResult;
            if (toolCallbackResolver != null && toolCallbackResolver.resolve(toolName) != null) {
                toolResult = toolCallbackResolver.resolve(toolName).call(toolInput);
            } else {
                toolResult = "【模拟工具调用】Tool [" + toolName + "] 执行完成";
            }
            output.put(StrUtil.blankToDefault(customOutputKey, node.getNodeCode() + "_tool_result"), toolResult);
        } else if ("ROUTER".equals(nodeType) || "CONDITION".equals(nodeType)) {
            // 路由节点仅负责标记与透传
            output.put("_routedAt", System.currentTimeMillis());
        } else {
            // 默认 CODE 节点
            output.put(StrUtil.blankToDefault(customOutputKey, node.getNodeCode() + "_output"), "Executed at " + LocalDateTime.now());
        }

        return output;
    }

    /**
     * 基于 SpEL 表达式计算下一跳（支持 #key、#state['key']、#context['key']）
     */
    private String evaluateNextNode(List<AiGraphEdge> allEdges, String currentNodeCode, Map<String, Object> workspace) {
        List<AiGraphEdge> outboundEdges = allEdges.stream()
                .filter(e -> currentNodeCode.equalsIgnoreCase(e.getFromNodeCode()))
                .toList();

        if (CollUtil.isEmpty(outboundEdges)) {
            log.info("[GraphEngine] 节点 [{}] 没有后续出边，默认到达 END", currentNodeCode);
            return "END";
        }

        StandardEvaluationContext spelContext = new StandardEvaluationContext(workspace);
        spelContext.setVariable("context", workspace);
        spelContext.setVariable("state", workspace);
        spelContext.setVariables(workspace);

        AiGraphEdge defaultEdge = null;
        for (AiGraphEdge edge : outboundEdges) {
            if ("CONDITIONAL".equalsIgnoreCase(edge.getConditionType())
                    && StrUtil.isNotBlank(edge.getConditionExpression())) {
                try {
                    Expression expression = spelParser.parseExpression(edge.getConditionExpression());
                    Boolean match = expression.getValue(spelContext, Boolean.class);
                    if (Boolean.TRUE.equals(match)) {
                        return edge.getToNodeCode();
                    }
                } catch (Exception e) {
                    log.error("[GraphEngine] 评估边 SpEL 表达式失败: edgeId={}, expr={}",
                            edge.getId(), edge.getConditionExpression(), e);
                }
            } else if (defaultEdge == null) {
                // 记录默认兜底边
                defaultEdge = edge;
            }
        }

        if (defaultEdge != null) {
            return defaultEdge.getToNodeCode();
        }
        return outboundEdges.get(0).getToNodeCode();
    }

    private Map<String, Object> parseJsonToMap(String json) {
        if (StrUtil.isBlank(json)) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("[GraphEngine] 反序列化工作区 JSON 失败: {}", json);
            return new HashMap<>();
        }
    }

    private String mapToJson(Map<String, Object> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }
}
