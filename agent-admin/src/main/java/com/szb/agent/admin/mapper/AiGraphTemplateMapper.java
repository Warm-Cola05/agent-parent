package com.szb.agent.admin.mapper;

import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.domain.AiGraphTemplate;
import com.szb.agent.admin.controller.admin.vo.graph.AiGraphTemplatePageReqVO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 智能体有环工作流模版 Mapper
 */
@Mapper
public interface AiGraphTemplateMapper extends BaseMapperX<AiGraphTemplate> {

    default PageResult<AiGraphTemplate> selectPage(AiGraphTemplatePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<AiGraphTemplate>()
                .likeIfPresent(AiGraphTemplate::getName, reqVO.getName())
                .likeIfPresent(AiGraphTemplate::getCode, reqVO.getCode())
                .eqIfPresent(AiGraphTemplate::getStatus, reqVO.getStatus())
                .orderByDesc(AiGraphTemplate::getId));
    }
}
