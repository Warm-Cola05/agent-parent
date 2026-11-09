package com.szb.agent.admin.mcp;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.szb.agent.admin.controller.admin.vo.mcp.AiMcpServerTestRespVO;
import com.szb.agent.admin.domain.AiMcpServer;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;
import reactor.core.scheduler.Schedulers;

import java.net.http.HttpRequest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 动态 MCP 客户端实例管理器与连接池
 */
@Slf4j
@Component
public class McpClientManager {

    @Resource
    private ObjectMapper objectMapper;

    /**
     * 运行时 MCP 客户端实例缓存池 (Key: serverId)
     */
    private final Map<Long, McpSyncClient> clientCache = new ConcurrentHashMap<>();

    /**
     * 测试 MCP 服务的连通性并获取工具能力清单
     *
     * @param server MCP 服务端配置
     * @return 连接测试结果及工具列表
     */
    public AiMcpServerTestRespVO testConnection(AiMcpServer server) {
        if (Schedulers.isNonBlockingThread(Thread.currentThread())) {
            try {
                return CompletableFuture.supplyAsync(() -> doTestConnection(server)).get(20, TimeUnit.SECONDS);
            } catch (Exception e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                log.error("[testConnection] MCP 服务 [{}] 异步测试异常: {}", server.getName(), cause.getMessage());
                return AiMcpServerTestRespVO.builder()
                        .id(server.getId())
                        .name(server.getName())
                        .status("error")
                        .capabilities(Collections.emptyList())
                        .lastConnectDt(LocalDateTime.now())
                        .errorMsg(cause.getMessage())
                        .build();
            }
        }
        return doTestConnection(server);
    }

    private AiMcpServerTestRespVO doTestConnection(AiMcpServer server) {
        McpSyncClient client = null;
        try {
            client = buildClient(server);
            client.initialize();
            McpSchema.ListToolsResult toolsResult = client.listTools();
            List<String> capabilities = new ArrayList<>();
            if (toolsResult != null && toolsResult.tools() != null) {
                for (McpSchema.Tool tool : toolsResult.tools()) {
                    capabilities.add(tool.name());
                }
            }
            // 测试成功，将实例放入缓存池（更新旧的）
            closeClient(server.getId());
            clientCache.put(server.getId(), client);

            return AiMcpServerTestRespVO.builder()
                    .id(server.getId())
                    .name(server.getName())
                    .status("connected")
                    .capabilities(capabilities)
                    .lastConnectDt(LocalDateTime.now())
                    .build();
        } catch (Exception e) {
            String detailMsg = extractErrorDetail(e);
            log.error("[testConnection] MCP 服务 [{}] 连接测试失败: {}", server.getName(), detailMsg, e);
            if (client != null) {
                try {
                    client.closeGracefully();
                } catch (Exception ignored) {
                }
            }
            closeClient(server.getId());

            return AiMcpServerTestRespVO.builder()
                    .id(server.getId())
                    .name(server.getName())
                    .status("error")
                    .capabilities(Collections.emptyList())
                    .lastConnectDt(LocalDateTime.now())
                    .errorMsg(detailMsg)
                    .build();
        }
    }

    private String extractErrorDetail(Throwable e) {
        if (e == null) return "未知异常";
        StringBuilder sb = new StringBuilder();
        sb.append(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        Throwable cur = e.getCause();
        while (cur != null && cur != e) {
            if (cur.getMessage() != null && !sb.toString().contains(cur.getMessage())) {
                sb.append(" -> ").append(cur.getMessage());
            }
            cur = cur.getCause();
        }
        return sb.toString();
    }

    /**
     * 获取或创建运行时的 McpSyncClient
     *
     * @param server MCP 服务端配置
     * @return 已完成初始化握手的 McpSyncClient
     */
    public McpSyncClient getOrCreateClient(AiMcpServer server) {
        if (server == null || server.getId() == null) {
            return null;
        }
        if (Schedulers.isNonBlockingThread(Thread.currentThread())) {
            try {
                return CompletableFuture.supplyAsync(() -> doGetOrCreateClient(server)).get(65, TimeUnit.SECONDS);
            } catch (Exception e) {
                log.warn("[getOrCreateClient] 异步获取 MCP 客户端 [{}] 失败: {}", server.getName(), e.getMessage());
                return null;
            }
        }
        return doGetOrCreateClient(server);
    }

    private McpSyncClient doGetOrCreateClient(AiMcpServer server) {
        return clientCache.compute(server.getId(), (id, existing) -> {
            if (existing != null && existing.isInitialized()) {
                return existing;
            }
            if (existing != null) {
                try {
                    existing.closeGracefully();
                } catch (Exception ignored) {
                }
            }
            try {
                McpSyncClient newClient = buildClient(server);
                newClient.initialize();
                return newClient;
            } catch (Exception e) {
                log.warn("[getOrCreateClient] 创建/连接 MCP 服务 [{}] 失败: {}", server.getName(), e.getMessage());
                return null;
            }
        });
    }

    /**
     * 根据 MCP 服务列表，动态组装 Spring AI ToolCallback 集合
     *
     * @param servers 启用的 MCP 服务实体列表
     * @return 工具回调清单
     */
    public List<ToolCallback> getToolCallbacks(List<AiMcpServer> servers) {
        if (CollUtil.isEmpty(servers)) {
            return Collections.emptyList();
        }

        List<ToolCallback> toolCallbacks = new ArrayList<>();
        for (AiMcpServer server : servers) {
            try {
                McpSyncClient client = getOrCreateClient(server);
                if (client != null) {
                    SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
                            .mcpClients(client)
                            .build();
                    ToolCallback[] callbacks = provider.getToolCallbacks();
                    CollUtil.addAll(toolCallbacks, callbacks);
                }
            } catch (Exception e) {
                log.warn("[getToolCallbacks] 获取 MCP Server [{}] 工具集合异常: {}", server.getName(), e.getMessage());
            }
        }
        return toolCallbacks;
    }

    /**
     * 根据服务配置构建 McpSyncClient 实例
     */
    private McpSyncClient buildClient(AiMcpServer server) {
        JacksonMcpJsonMapper jsonMapper = new JacksonMcpJsonMapper(objectMapper);
        McpClientTransport transport;
        Integer type = server.getTransportType();

        if (type == null || type == 1) { // 1: SSE
            HttpClientSseClientTransport.Builder builder = HttpClientSseClientTransport.builder(server.getEndpoint())
                    .jsonMapper(jsonMapper);
            builder.customizeRequest(req -> {
                req.header("User-Agent", "Mozilla/5.0 (compatible; AgentPlatform-MCP/1.0)");
                if (server.getAuthType() != null && server.getAuthType() > 0 && server.getAuthConfig() != null) {
                    applyAuth(req, server.getAuthType(), server.getAuthConfig());
                }
            });
            transport = builder.build();
        } else if (type == 2) { // 2: Streamable HTTP
            HttpClientStreamableHttpTransport.Builder builder = HttpClientStreamableHttpTransport.builder(server.getEndpoint())
                    .jsonMapper(jsonMapper);
            builder.customizeRequest(req -> {
                req.header("User-Agent", "Mozilla/5.0 (compatible; AgentPlatform-MCP/1.0)");
                if (server.getAuthType() != null && server.getAuthType() > 0 && server.getAuthConfig() != null) {
                    applyAuth(req, server.getAuthType(), server.getAuthConfig());
                }
            });
            transport = builder.build();
        } else if (type == 3) { // 3: Stdio
            ServerParameters.Builder paramBuilder = ServerParameters.builder(server.getCommand());
            if (CollUtil.isNotEmpty(server.getArgs())) {
                paramBuilder.args(server.getArgs());
            }
            Map<String, String> env = new HashMap<>();
            String currentPath = System.getenv("PATH");
            String defaultPaths = "/usr/local/bin:/usr/bin:/bin:/usr/sbin:/sbin:/opt/homebrew/bin";
            env.put("PATH", StrUtil.isNotBlank(currentPath) ? currentPath + ":" + defaultPaths : defaultPaths);
            if (server.getEnvVars() != null && !server.getEnvVars().isEmpty()) {
                env.putAll(server.getEnvVars());
            }
            paramBuilder.env(env);
            transport = new StdioClientTransport(paramBuilder.build(), jsonMapper);
        } else {
            throw new IllegalArgumentException("不支持的 MCP 传输协议类型: " + type);
        }

        Duration timeout = (type != null && type == 3) ? Duration.ofSeconds(60) : Duration.ofSeconds(20);
        return McpClient.sync(transport)
                .requestTimeout(timeout)
                .build();
    }

    /**
     * 配置 HTTP 传输协议请求头认证
     */
    private void applyAuth(HttpRequest.Builder req, Integer authType, Map<String, Object> authConfig) {
        if (authType == null || authConfig == null) {
            return;
        }
        if (authType == 1) { // API Key
            String key = StrUtil.blankToDefault((String) authConfig.get("key"), "X-API-Key");
            String value = (String) authConfig.get("value");
            if (StrUtil.isNotBlank(value)) {
                req.header(key, value);
            }
        } else if (authType == 2) { // Bearer Token
            String token = (String) authConfig.get("token");
            if (StrUtil.isNotBlank(token)) {
                token = token.trim();
                String headerVal = StrUtil.startWithIgnoreCase(token, "Bearer ") ? token : "Bearer " + token;
                req.header("Authorization", headerVal);
            }
        } else if (authType == 3) { // OAuth
            String token = (String) authConfig.get("token");
            if (StrUtil.isNotBlank(token)) {
                token = token.trim();
                String headerVal = StrUtil.startWithIgnoreCase(token, "Bearer ") ? token : "Bearer " + token;
                req.header("Authorization", headerVal);
            }
        }
    }

    /**
     * 优雅关闭并释放指定服务实例
     */
    public void closeClient(Long serverId) {
        if (serverId == null) {
            return;
        }
        McpSyncClient client = clientCache.remove(serverId);
        if (client != null) {
            try {
                client.closeGracefully();
            } catch (Exception e) {
                log.warn("[closeClient] 关闭 MCP 客户端 [{}] 异常: {}", serverId, e.getMessage());
            }
        }
    }

    @PreDestroy
    public void closeAll() {
        log.info("[closeAll] 正在关闭所有运行中的动态 MCP 客户端连接, 数量: {}", clientCache.size());
        clientCache.forEach((id, client) -> {
            try {
                client.closeGracefully();
            } catch (Exception ignored) {
            }
        });
        clientCache.clear();
    }
}
