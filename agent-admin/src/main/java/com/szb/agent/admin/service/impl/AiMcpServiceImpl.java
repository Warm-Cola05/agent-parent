package com.szb.agent.admin.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.szb.agent.admin.controller.admin.vo.mcp.McpClientRespVO;
import com.szb.agent.admin.controller.admin.vo.mcp.McpToolExecuteReqVO;
import com.szb.agent.admin.service.AiMcpService;
import io.modelcontextprotocol.client.McpSyncClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * AI MCP 客户端与服务端管理 Service 实现类
 */
@Slf4j
@Service
public class AiMcpServiceImpl implements AiMcpService {

    @SuppressWarnings("SpringJavaAutowiredFieldsWarningInspection")
    @Autowired(required = false)
    private List<McpSyncClient> mcpClients;

    @SuppressWarnings("SpringJavaAutowiredFieldsWarningInspection")
    @Autowired(required = false)
    private McpClientCommonProperties mcpClientCommonProperties;

    @Override
    public List<McpClientRespVO> getConnectedMcpClients() {
        if (CollUtil.isEmpty(mcpClients)) {
            return Collections.emptyList();
        }

        List<McpClientRespVO> respList = new ArrayList<>();

        for (McpSyncClient mcpClient : mcpClients) {
            if (mcpClient == null || mcpClient.getClientInfo() == null) {
                continue;
            }
            String fullName = mcpClient.getClientInfo().name();
            String simpleName = fullName;
            if (fullName != null && fullName.contains(" - ")) {
                simpleName = fullName.substring(fullName.lastIndexOf(" - ") + 3).trim();
            }

            String serverName = mcpClient.getServerInfo() != null ? mcpClient.getServerInfo().name() : "";
            String serverVersion = mcpClient.getServerInfo() != null ? mcpClient.getServerInfo().version() : "";

            List<McpClientRespVO.McpToolVO> toolVOList = new ArrayList<>();
            try {
                SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
                        .mcpClients(mcpClient)
                        .build();
                ToolCallback[] callbacks = provider.getToolCallbacks();
                for (ToolCallback callback : callbacks) {
                    if (callback != null) {
                        callback.getToolDefinition();
                        toolVOList.add(McpClientRespVO.McpToolVO.builder()
                                .name(callback.getToolDefinition().name())
                                .description(callback.getToolDefinition().description())
                                .inputSchema(callback.getToolDefinition().inputSchema())
                                .build());
                    }
                }
            } catch (Exception e) {
                log.warn("[getConnectedMcpClients] 获取 MCP 客户端 [{}] 工具列表失败: {}", fullName, e.getMessage());
            }

            respList.add(McpClientRespVO.builder()
                    .clientName(fullName)
                    .simpleName(simpleName)
                    .serverName(serverName)
                    .serverVersion(serverVersion)
                    .tools(toolVOList)
                    .build());
        }
        return respList;
    }

    @Override
    public String executeMcpTool(McpToolExecuteReqVO executeReqVO) {
        if (CollUtil.isEmpty(mcpClients)) {
            return "当前系统未启用或未连接任何 MCP 客户端";
        }

        String targetClientName = executeReqVO.getClientName();
        String targetToolName = executeReqVO.getToolName();
        String arguments = StrUtil.blankToDefault(executeReqVO.getArguments(), "{}");

        String clientPrefix = (mcpClientCommonProperties != null && StrUtil.isNotBlank(mcpClientCommonProperties.getName()))
                ? mcpClientCommonProperties.getName() : "agent-admin";
        String fullName = clientPrefix + " - " + targetClientName;

        for (McpSyncClient mcpClient : mcpClients) {
            if (mcpClient == null || mcpClient.getClientInfo() == null) {
                continue;
            }
            String currentName = mcpClient.getClientInfo().name();
            boolean matched = ObjUtil.equal(currentName, fullName)
                    || ObjUtil.equal(currentName, targetClientName)
                    || (currentName != null && currentName.endsWith(targetClientName));

            if (!matched) {
                continue;
            }

            try {
                SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
                        .mcpClients(mcpClient)
                        .build();
                ToolCallback[] callbacks = provider.getToolCallbacks();
                for (ToolCallback callback : callbacks) {
                    if (callback != null) {
                        callback.getToolDefinition();
                        if (ObjUtil.equal(callback.getToolDefinition().name(), targetToolName)) {
                            log.info("[executeMcpTool] 触发 MCP 工具调用, client: {}, tool: {}, arguments: {}",
                                    currentName, targetToolName, arguments);
                            return callback.call(arguments);
                        }
                    }
                }
                return String.format("在 MCP 客户端 [%s] 中未找到名为 [%s] 的工具", targetClientName, targetToolName);
            } catch (Exception e) {
                log.error("[executeMcpTool] 执行 MCP 工具异常, client: {}, tool: {}", targetClientName, targetToolName, e);
                return "【MCP 工具调用异常】: " + e.getMessage();
            }
        }
        return String.format("未找到名称匹配的 MCP 客户端: %s", targetClientName);
    }
}
