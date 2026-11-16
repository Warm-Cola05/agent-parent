package com.szb.agent.admin.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.controller.admin.vo.mcp.AiMcpServerPageReqVO;
import com.szb.agent.admin.controller.admin.vo.mcp.AiMcpServerSaveReqVO;
import com.szb.agent.admin.controller.admin.vo.mcp.AiMcpServerTestRespVO;
import com.szb.agent.admin.domain.AiChatRole;
import com.szb.agent.admin.domain.AiMcpServer;
import com.szb.agent.admin.mapper.AiChatRoleMapper;
import com.szb.agent.admin.mapper.AiMcpServerMapper;
import com.szb.agent.admin.mcp.McpClientManager;
import com.szb.agent.admin.service.AiMcpServerService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.Collections;
import java.util.List;

import static com.szb.agent.admin.common.constants.ErrorCodeConstants.MCP_SERVER_NAME_EXISTS;
import static com.szb.agent.admin.common.constants.ErrorCodeConstants.MCP_SERVER_NOT_EXISTS;
import static com.szb.agent.admin.common.exception.util.ServiceExceptionUtil.exception;

/**
 * AI MCP 服务端配置 Service 实现类
 */
@Slf4j
@Service
@Validated
public class AiMcpServerServiceImpl implements AiMcpServerService {

    @Resource
    private AiMcpServerMapper mcpServerMapper;

    @Resource
    private AiChatRoleMapper chatRoleMapper;

    @Resource
    private McpClientManager mcpClientManager;

    @Override
    public Long createMcpServer(AiMcpServerSaveReqVO createReqVO) {
        // 校验服务名称唯一性
        validateMcpServerNameUnique(null, createReqVO.getName());

        AiMcpServer server = BeanUtils.toBean(createReqVO, AiMcpServer.class);
        server.setStatus("disconnected");
        server.setCapabilities(Collections.emptyList());
        mcpServerMapper.insert(server);
        return server.getId();
    }

    @Override
    public void updateMcpServer(AiMcpServerSaveReqVO updateReqVO) {
        // 校验存在
        validateMcpServerExists(updateReqVO.getId());
        // 校验服务名称唯一性
        validateMcpServerNameUnique(updateReqVO.getId(), updateReqVO.getName());

        // 更新数据库
        AiMcpServer updateObj = BeanUtils.toBean(updateReqVO, AiMcpServer.class);
        mcpServerMapper.updateById(updateObj);

        // 关闭/重置缓存中的客户端实例，下次调用时使用新配置重建
        mcpClientManager.closeClient(updateReqVO.getId());
    }

    @Override
    public void deleteMcpServer(Long id) {
        // 校验存在
        AiMcpServer server = validateMcpServerExists(id);

        // 检查是否有智能体正在绑定使用该 MCP 服务
        List<AiChatRole> roles = chatRoleMapper.selectList();
        if (CollUtil.isNotEmpty(roles)) {
            for (AiChatRole role : roles) {
                if (CollUtil.isNotEmpty(role.getMcpServerIds()) && role.getMcpServerIds().contains(id)) {
                    throw exception(MCP_SERVER_NOT_EXISTS, String.format("删除失败：智能体角色【%s】仍在绑定使用该 MCP 服务，请先解除关联", role.getName()));
                }
            }
        }

        // 释放运行时资源
        mcpClientManager.closeClient(id);

        // 执行逻辑删除
        mcpServerMapper.deleteById(id);
    }

    @Override
    public AiMcpServer getMcpServer(Long id) {
        return mcpServerMapper.selectById(id);
    }

    @Override
    public PageResult<AiMcpServer> getMcpServerPage(AiMcpServerPageReqVO pageReqVO) {
        return mcpServerMapper.selectPage(pageReqVO);
    }

    @Override
    public List<AiMcpServer> getMcpServerList() {
        return mcpServerMapper.selectList();
    }

    @Override
    public AiMcpServerTestRespVO testConnection(Long id) {
        AiMcpServer server = validateMcpServerExists(id);
        AiMcpServerTestRespVO testResult = mcpClientManager.testConnection(server);

        // 将连接测试后的状态、能力清单与最新测试时间同步写回数据库
        AiMcpServer updateDo = AiMcpServer.builder()
                .id(id)
                .status(testResult.getStatus())
                .capabilities(testResult.getCapabilities())
                .lastConnectDt(testResult.getLastConnectDt())
                .build();
        mcpServerMapper.updateById(updateDo);

        return testResult;
    }

    @Override
    public List<AiMcpServer> getMcpServerListByIds(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyList();
        }
        return mcpServerMapper.selectListByIds(ids);
    }

    private AiMcpServer validateMcpServerExists(Long id) {
        AiMcpServer server = mcpServerMapper.selectById(id);
        if (server == null) {
            throw exception(MCP_SERVER_NOT_EXISTS);
        }
        return server;
    }

    private void validateMcpServerNameUnique(Long id, String name) {
        AiMcpServer existing = mcpServerMapper.selectByName(name);
        if (existing == null) {
            return;
        }
        // 如果 id 为空，表示新增，同名则冲突；如果 id 不相等，表示修改为其他人已使用的名字
        if (id == null || !ObjUtil.equal(existing.getId(), id)) {
            throw exception(MCP_SERVER_NAME_EXISTS);
        }
    }
}
