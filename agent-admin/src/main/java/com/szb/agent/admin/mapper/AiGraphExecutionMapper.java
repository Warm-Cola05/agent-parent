package com.szb.agent.admin.mapper;

import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.domain.AiGraphExecution;
import com.szb.agent.admin.controller.admin.vo.graph.AiGraphExecutionPageReqVO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 工作流运行实例 Mapper
 */
@Mapper
public interface AiGraphExecutionMapper extends BaseMapperX<AiGraphExecution> {

    default PageResult<AiGraphExecution> selectPage(AiGraphExecutionPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<AiGraphExecution>()
                .eqIfPresent(AiGraphExecution::getGraphId, reqVO.getGraphId())
                .eqIfPresent(AiGraphExecution::getStatus, reqVO.getStatus())
                .likeIfPresent(AiGraphExecution::getCode, reqVO.getCode())
                .orderByDesc(AiGraphExecution::getId));
    }
}
