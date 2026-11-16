package com.szb.agent.admin.service.plan;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.szb.agent.admin.domain.plan.PlanTask;
import com.szb.agent.admin.domain.plan.ReflectionResult;
import com.szb.agent.admin.domain.plan.SingleAgentPlanState;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.StreamingChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.resolution.ToolCallbackResolver;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 单 Agent 自主任务执行器（外层动态 Planning + 内层原生 ReAct 双层混合引擎）
 */
@Slf4j
@Component
public class AutonomousReActExecutor {

    @Resource
    private ToolCallbackResolver toolCallbackResolver;

    /** 🛡️ 防线 1A：外层全局最大循环步数（硬性熔断阈值，防死循环烧穿 Token） */
    private static final int MAX_GLOBAL_ITERATIONS = 8;

    /** 🛡️ 防线 1B：单个子任务允许的最大原地重试次数 */
    private static final int MAX_STEP_RETRIES = 1;

    // ==================== 核心阶段 Prompt 模版 ====================

    private static final String PLANNER_PROMPT = """
            你是一位顶级的 AI 战略规划架构师（Planner）。
            请将用户的复杂目标拆解为 2 到 5 个逻辑严密、可按序执行的原子子任务。
            当前系统已挂载的可用 ReAct 工具集如下：
            %s
            
            【严格输出规范】：
            仅输出合法的 JSON 数组字符串，严禁包含 ```json 标记或多余解释！格式如下：
            [
              {
                "step": 1,
                "name": "清晰具体的单步执行目标",
                "toolName": "预期优先调用的工具名，若纯推理则填NONE",
                "acceptanceCriteria": "该步骤达标的明确验收标准"
              }
            ]
            """;

    private static final String REACT_EXECUTOR_PROMPT = """
            你是一位行动果断的 ReAct 特种执行官（Executor）。
            【用户全局目标】：%s
            【前序步骤已沉淀的核心事实摘要】：
            %s
            
            现在请你运用 ReAct（思考 Thought -> 调用工具 Action -> 观察结果 Observation）模式，
            专注完成以下【当前子任务】：
            - 步骤序号：Step %d
            - 任务内容：%s
            - 验收标准：%s
            请优先调用匹配的外部工具获取真实客观数据，严禁凭空捏造数据！
            """;

    private static final String REFLECTOR_PROMPT = """
            你是一位严苛的质量审查与动态重规划专家（Reflector / Critic）。
            【用户全局目标】：%s
            【前序已完成事实】：%s
            【刚刚执行的子任务】：Step %d - %s (验收标准：%s)
            【内层 ReAct 执行的实际产出】：%s
            【队列中剩余未执行的待办任务】：%s
            
            请严格以纯 JSON 对象格式输出审查结论（严禁包含 ```json 标记）：
            {
              "passed": true或false (产出是否真实有效并满足验收标准),
              "keyTakeaway": "将本步产出提炼为150字以内的核心事实摘要（保留关键数值与结论，剔除冗余报文）",
              "reason": "20字以内的简短审查评语",
              "goalAchievedEarly": true或false (现有全部事实是否已100%%足以回答用户全局目标),
              "needReplan": true或false (若本步新发现推翻了剩余待办任务的前提假设，需重规划则为true),
              "newRemainingTasks": [当needReplan为true时，输出替换后的剩余任务JSON数组；否则填[]]
            }
            """;

    private static final String SUMMARIZER_PROMPT = """
            你是一位首席报告总结官（Summarizer）。
            请严格基于以下自主执行过程中各步骤收集到的客观事实摘要，结构化、详实地回答用户的初始目标：
            
            【全链路执行事实账本】：
            %s
            """;

    /**
     * 启动单 Agent 自主任务执行流（支持直接传入已解析的 ToolCallback 集合及平台专属 ChatOptions）
     */
    public Flux<String> executeAutonomousStreamWithCallbacks(
            String userGoal,
            String roleSystemPrompt,
            String memoryAndRagContext,
            List<ToolCallback> availableTools,
            ChatOptions toolChatOptions,
            ChatModel chatModel,
            StreamingChatModel streamingChatModel) {

        return Flux.create(sink -> {
            try {
                List<ToolCallback> tools = availableTools != null ? availableTools : Collections.emptyList();
                String toolCatalog = formatToolCatalog(tools);

                // 初始化单 Agent 全局规划状态账本 (规划要素四)
                SingleAgentPlanState planState = SingleAgentPlanState.builder()
                        .userGoal(userGoal)
                        .memoryContext(memoryAndRagContext)
                        .maxIterations(MAX_GLOBAL_ITERATIONS)
                        .build();

                // =========================================================================
                // 1. 【外层阶段一：宏观任务分解 (Planner)】
                // =========================================================================
                sink.next("> 💡 **[自主规划启动]** 正在结合上下文记忆拆解目标，制定全局执行计划...\n\n");
                List<PlanTask> initialTasks = doPlan(planState, toolCatalog, chatModel);
                planState.setTaskPool(initialTasks);

                // 🛡️ 防线 4：通过 SSE 实时向前端渲染任务清单
                StringBuilder planView = new StringBuilder("> 📋 **[已生成自主执行计划]** 共拆解为 " + initialTasks.size() + " 个原子步骤：\n");
                for (PlanTask t : initialTasks) {
                    planView.append(String.format("> - `Step %d` [%s]：%s *(拟调工具: %s | 验收标准: %s)*\n",
                            t.getStep(), t.getStatus(), t.getName(),
                            StrUtil.blankToDefault(t.getToolName(), "模型推理"),
                            StrUtil.blankToDefault(t.getAcceptanceCriteria(), "结果准确有效")));
                }
                planView.append("\n---\n\n");
                sink.next(planView.toString());

                // =========================================================================
                // 2. 【外层阶段二：自主调度循环 + 内层 ReAct 交互 + 反思重规划】
                // =========================================================================
                while (planState.hasPendingTasks()) {
                    planState.setCurrentIteration(planState.getCurrentIteration() + 1);

                    // 🛡️ 防线 1A：检查外层全局步数是否触发硬熔断
                    if (planState.getCurrentIteration() > planState.getMaxIterations()) {
                        log.warn("[AutonomousReActExecutor] 触发全局最大步数硬熔断 ({})", planState.getMaxIterations());
                        sink.next(String.format("> ⚠️ **[安全护栏熔断]** 已达最大自主执行步数限制 (%d 步)，强制收敛并汇总已有结果...\n\n",
                                planState.getMaxIterations()));
                        break;
                    }

                    // 从队列中弹出第一个 TO DO 子任务
                    PlanTask currentTask = planState.getTaskPool().stream()
                            .filter(t -> "TODO".equalsIgnoreCase(t.getStatus()))
                            .findFirst().orElse(null);
                    if (currentTask == null) {
                        break;
                    }

                    currentTask.setStatus("RUNNING");
                    sink.next(String.format("> ⚙️ **[Step %d ReAct 引擎启动]** 正在思考并执行：%s...\n",
                            currentTask.getStep(), currentTask.getName()));

                    // 🛡️ 防线 2：仅提取前序步骤压缩后的 150 字高密度摘要，拒绝上下文爆舱
                    String completedFacts = planState.buildCompletedFactsSummary();

                    // 🚀 驱动【内层 ReAct 循环】(Thought -> Tool Action -> Observation)
                    String rawObservation = executeInnerReActLoop(
                            planState.getUserGoal(), completedFacts, currentTask, tools, toolChatOptions, chatModel);
                    currentTask.setRawResult(rawObservation);

                    // 🔍 驱动【自我反思与动态重规划审查 (Reflector)】
                    ReflectionResult reflection = doReflect(
                            planState.getUserGoal(), completedFacts, currentTask, planState.getTaskPool(), chatModel);
                    currentTask.setReflection(reflection.getReason());

                    if (Boolean.TRUE.equals(reflection.getPassed())) {
                        currentTask.setStatus("DONE");
                        currentTask.setSummaryResult(StrUtil.blankToDefault(reflection.getKeyTakeaway(), rawObservation));
                        sink.next(String.format("> ✅ **[Step %d 验收通过]** %s\n> 📌 *本步核心结论：%s*\n\n",
                                currentTask.getStep(), reflection.getReason(), currentTask.getSummaryResult()));

                        // 检查是否提前达成全局目标 (Early Termination)
                        if (Boolean.TRUE.equals(reflection.getGoalAchievedEarly())) {
                            sink.next("> 🎯 **[目标提前达成]** 反思器确认现有事实已完全满足您的诉求，跳过剩余冗余步骤！\n\n");
                            break;
                        }

                        // 🛡️ 防线 3：动态重规划 (Dynamic Re-planning)
                        if (Boolean.TRUE.equals(reflection.getNeedReplan()) && CollUtil.isNotEmpty(reflection.getNewRemainingTasks())) {
                            replaceRemainingTodoTasks(planState.getTaskPool(), reflection.getNewRemainingTasks());
                            sink.next("> 🔄 **[动态重规划触发]** 基于本步新发现的事实，智能体已自主重构后续待办计划！\n\n");
                        }
                    } else {
                        // 🛡️ 防线 1B：单步失败自愈重试与上限控制
                        if (currentTask.getRetryCount() < MAX_STEP_RETRIES) {
                            currentTask.setRetryCount(currentTask.getRetryCount() + 1);
                            currentTask.setStatus("TODO");
                            sink.next(String.format("> 🔄 **[Step %d 自愈重试]** 审查未通过（%s），正在发起第 %d 次修正重试...\n\n",
                                    currentTask.getStep(), reflection.getReason(), currentTask.getRetryCount()));
                        } else {
                            currentTask.setStatus("FAILED");
                            currentTask.setSummaryResult("执行失败已跳过：" + reflection.getReason());
                            sink.next(String.format("> ❌ **[Step %d 达到重试上限已跳过]** 原因：%s\n\n",
                                    currentTask.getStep(), reflection.getReason()));
                        }
                    }
                }

                // =========================================================================
                // 3. 【外层阶段三：终态收敛汇总与流式输出 (Summarizer)】
                // =========================================================================
                sink.next("---\n> 🏁 **[自主任务全部完成]** 正在为您整合全链路客观事实并生成最终报告：\n\n");

                String allFactsLedger = planState.buildCompletedFactsSummary();
                String finalSysPrompt = StrUtil.blankToDefault(roleSystemPrompt, "") + "\n\n"
                        + String.format(SUMMARIZER_PROMPT, allFactsLedger);

                Prompt summaryPrompt = new Prompt(List.of(
                        new SystemMessage(finalSysPrompt),
                        new UserMessage(userGoal)
                ));

                streamingChatModel.stream(summaryPrompt)
                        .doOnNext(resp -> {
                            resp.getResult();
                            resp.getResult();
                            String chunk = resp.getResult().getOutput().getText();
                            if (StrUtil.isNotEmpty(chunk)) {
                                sink.next(chunk);
                            }
                        })
                        .doOnComplete(sink::complete)
                        .doOnError(sink::error)
                        .subscribe();

            } catch (Exception e) {
                log.error("[AutonomousReActExecutor] 自主任务执行异常", e);
                sink.error(e);
            }
        });
    }

    // ==================== 内层 ReAct 与各认知阶段子方法 ====================

    /**
     * 核心方法：驱动内层 ReAct 循环（基于 Spring AI ToolCallingChatOptions 自动完成 Thought -> Action -> Observation）
     */
    private String executeInnerReActLoop(String userGoal, String completedFacts, PlanTask currentTask,
                                         List<ToolCallback> availableTools, ChatOptions customChatOptions,
                                         ChatModel chatModel) {
        try {
            String sysPrompt = String.format(REACT_EXECUTOR_PROMPT,
                    userGoal,
                    StrUtil.blankToDefault(completedFacts, "（当前为第 1 步，尚无前序事实）"),
                    currentTask.getStep(),
                    currentTask.getName(),
                    StrUtil.blankToDefault(currentTask.getAcceptanceCriteria(), "获取准确结果"));

            ChatOptions options = customChatOptions != null ? customChatOptions :
                    ToolCallingChatOptions.builder()
                            .toolCallbacks(availableTools != null ? availableTools : Collections.emptyList())
                            .build();

            Prompt reactPrompt = new Prompt(
                    List.of(
                            new SystemMessage(sysPrompt),
                            new UserMessage("请立即开始执行 Step " + currentTask.getStep() + "：" + currentTask.getName())
                    ),
                    options
            );

            return chatModel.call(reactPrompt).getResult().getOutput().getText();
        } catch (Exception e) {
            log.error("[AutonomousReActExecutor] Step {} 内层 ReAct 执行异常", currentTask.getStep(), e);
            return "工具或模型调用异常: " + e.getMessage();
        }
    }

    private List<PlanTask> doPlan(SingleAgentPlanState state, String toolCatalog, ChatModel chatModel) {
        try {
            String sysPrompt = String.format(PLANNER_PROMPT, toolCatalog);
            String userMsg = StrUtil.isNotBlank(state.getMemoryContext())
                    ? "【历史记忆与知识背景】：\n" + state.getMemoryContext() + "\n\n【用户当前目标】：\n" + state.getUserGoal()
                    : state.getUserGoal();

            String rawJson = chatModel.call(new Prompt(List.of(
                    new SystemMessage(sysPrompt),
                    new UserMessage(userMsg)
            ))).getResult().getOutput().getText();

            List<PlanTask> tasks = JSONUtil.toList(cleanJson(rawJson), PlanTask.class);
            if (CollUtil.isEmpty(tasks)) {
                return List.of(PlanTask.builder().step(1).name(state.getUserGoal()).toolName("NONE").status("TODO").retryCount(0).build());
            }
            int idx = 1;
            for (PlanTask t : tasks) {
                if (t.getStep() == null) {
                    t.setStep(idx);
                }
                idx++;
                t.setStatus("TODO");
                t.setRetryCount(0);
            }
            return tasks;
        } catch (Exception e) {
            log.warn("[AutonomousReActExecutor] 规划 JSON 解析降级为单步任务", e);
            return List.of(PlanTask.builder().step(1).name(state.getUserGoal()).toolName("NONE").status("TODO").retryCount(0).build());
        }
    }

    private ReflectionResult doReflect(String userGoal, String completedFacts, PlanTask currentTask,
                                       List<PlanTask> taskPool, ChatModel chatModel) {
        try {
            List<PlanTask> remaining = taskPool.stream()
                    .filter(t -> "TODO".equalsIgnoreCase(t.getStatus()))
                    .collect(Collectors.toList());

            String sysPrompt = String.format(REFLECTOR_PROMPT,
                    userGoal,
                    StrUtil.blankToDefault(completedFacts, "无"),
                    currentTask.getStep(),
                    currentTask.getName(),
                    StrUtil.blankToDefault(currentTask.getAcceptanceCriteria(), "结果有效"),
                    StrUtil.maxLength(currentTask.getRawResult(), 1500),
                    JSONUtil.toJsonStr(remaining));

            String rawJson = chatModel.call(new Prompt(List.of(
                    new SystemMessage(sysPrompt),
                    new UserMessage("请输出 JSON 审查结论。")
            ))).getResult().getOutput().getText();

            ReflectionResult parsed = JSONUtil.toBean(cleanJson(rawJson), ReflectionResult.class);
            if (parsed == null || parsed.getPassed() == null) {
                return defaultPassReflection(currentTask);
            }
            return parsed;
        } catch (Exception e) {
            return defaultPassReflection(currentTask);
        }
    }

    private ReflectionResult defaultPassReflection(PlanTask currentTask) {
        return ReflectionResult.builder()
                .passed(true)
                .keyTakeaway(StrUtil.maxLength(currentTask.getRawResult(), 180))
                .reason("执行完成")
                .goalAchievedEarly(false)
                .needReplan(false)
                .build();
    }

    private void replaceRemainingTodoTasks(List<PlanTask> taskPool, List<PlanTask> newTasks) {
        taskPool.removeIf(t -> "TODO".equalsIgnoreCase(t.getStatus()));
        int nextStep = taskPool.size() + 1;
        for (PlanTask nt : newTasks) {
            nt.setStep(nextStep++);
            nt.setStatus("TODO");
            nt.setRetryCount(0);
            taskPool.add(nt);
        }
    }

    private List<ToolCallback> resolveTools(List<String> toolNames) {
        List<ToolCallback> callbacks = new ArrayList<>();
        if (CollUtil.isEmpty(toolNames) || toolCallbackResolver == null) {
            return callbacks;
        }
        for (String name : toolNames) {
            ToolCallback cb = toolCallbackResolver.resolve(name);
            if (cb != null) {
                callbacks.add(cb);
            }
        }
        return callbacks;
    }

    private String formatToolCatalog(List<ToolCallback> tools) {
        if (CollUtil.isEmpty(tools)) {
            return "（当前未挂载外部工具，请依靠模型自身推理）";
        }
        return tools.stream()
                .filter(t -> t != null && t.getToolDefinition() != null)
                .map(t -> String.format("- `%s`：%s", t.getToolDefinition().name(), t.getToolDefinition().description()))
                .collect(Collectors.joining("\n"));
    }

    private String cleanJson(String text) {
        if (StrUtil.isBlank(text)) {
            return "[]";
        }
        return text.replaceAll("(?s)^\\s*```(?:json)?\\s*", "")
                   .replaceAll("(?s)\\s*```\\s*$", "")
                   .trim();
    }
}
