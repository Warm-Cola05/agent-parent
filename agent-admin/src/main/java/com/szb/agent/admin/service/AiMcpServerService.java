package com.szb.agent.admin.service;

import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.mcp.AiMcpServerPageReqVO;
import com.szb.agent.admin.controller.admin.vo.mcp.AiMcpServerSaveReqVO;
import com.szb.agent.admin.controller.admin.vo.mcp.AiMcpServerTestRespVO;
import com.szb.agent.admin.domain.AiMcpServer;

import java.util.List;

/**
 * AI MCP 服务端配置 Service 接口
 */
public interface AiMcpServerService {

    /**
     * 创建 MCP 服务端配置
     *
     * @param createReqVO 创建参数
     * @return 服务编号
     */
    Long createMcpServer(AiMcpServerSaveReqVO createReqVO);

    /**
     * 更新 MCP 服务端配置
     *
     * @param updateReqVO 更新参数
     */
    void updateMcpServer(AiMcpServerSaveReqVO updateReqVO);

    /**
     * 删除 MCP 服务端配置
     *
     * @param id 服务编号
     */
    void deleteMcpServer(Long id);

    /**
     * 获得指定 MCP 服务端配置
     *
     * @param id 服务编号
     * @return MCP 服务详情
     */
    AiMcpServer getMcpServer(Long id);

    /**
     * 分页查询 MCP 服务端配置
     *
     * @param pageReqVO 分页过滤参数
     * @return 分页结果
     */
    PageResult<AiMcpServer> getMcpServerPage(AiMcpServerPageReqVO pageReqVO);

    /**
     * 获得所有已启用的 MCP 服务端列表（用于下拉选择）
     *
     * @return MCP 服务列表
     */
    List<AiMcpServer> getMcpServerList();

    /**
     * 测试 MCP 服务连通性并更新状态与工具清单
     *
     * @param id 服务编号
     * @return 测试结果及工具列表
     */
    AiMcpServerTestRespVO testConnection(Long id);

    /**
     * 根据 MCP 服务编号集合批量查询服务实体
     *
     * @param ids 服务编号列表
     * @return MCP 服务列表
     */
    List<AiMcpServer> getMcpServerListByIds(List<Long> ids);
}
