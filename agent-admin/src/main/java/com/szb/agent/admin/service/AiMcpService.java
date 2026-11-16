package com.szb.agent.admin.service;

import com.szb.agent.admin.controller.admin.vo.mcp.McpClientRespVO;
import com.szb.agent.admin.controller.admin.vo.mcp.McpToolExecuteReqVO;

import java.util.List;

/**
 * AI MCP 客户端与服务端管理 Service 接口
 */
public interface AiMcpService {

    /**
     * 获取当前系统已注册/已连接的所有 MCP 客户端及其导出的工具清单
     *
     * @return 客户端列表与工具详情
     */
    List<McpClientRespVO> getConnectedMcpClients();

    /**
     * 调试/执行指定的 MCP 工具
     *
     * @param executeReqVO 执行参数 (包含 clientName, toolName, arguments)
     * @return 工具执行响应文本
     */
    String executeMcpTool(McpToolExecuteReqVO executeReqVO);
}
