package com.szb.agent.admin.mapper;

import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.mcp.AiMcpServerPageReqVO;
import com.szb.agent.admin.domain.AiMcpServer;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * AI MCP 服务端配置 Mapper
 */
@Mapper
public interface AiMcpServerMapper extends BaseMapperX<AiMcpServer> {

    default PageResult<AiMcpServer> selectPage(AiMcpServerPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<AiMcpServer>()
                .likeIfPresent(AiMcpServer::getName, reqVO.getName())
                .eqIfPresent(AiMcpServer::getTransportType, reqVO.getTransportType())
                .eqIfPresent(AiMcpServer::getStatus, reqVO.getStatus())
                .betweenIfPresent(AiMcpServer::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(AiMcpServer::getId));
    }

    default AiMcpServer selectByName(String name) {
        return selectOne(AiMcpServer::getName, name);
    }

    default List<AiMcpServer> selectListByIds(List<Long> ids) {
        return selectList(new LambdaQueryWrapperX<AiMcpServer>().in(AiMcpServer::getId, ids));
    }
}
