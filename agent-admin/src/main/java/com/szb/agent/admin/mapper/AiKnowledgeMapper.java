package com.szb.agent.admin.mapper;

import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.domain.AiKnowledge;
import com.szb.agent.admin.controller.admin.vo.knowledge.AiKnowledgePageReqVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * AI 知识库 Mapper
 */
@Mapper
public interface AiKnowledgeMapper extends BaseMapperX<AiKnowledge> {

    default PageResult<AiKnowledge> selectPage(AiKnowledgePageReqVO pageReqVO) {
        return selectPage(pageReqVO, new LambdaQueryWrapperX<AiKnowledge>()
                .likeIfPresent(AiKnowledge::getName, pageReqVO.getName())
                .eqIfPresent(AiKnowledge::getStatus, pageReqVO.getStatus())
                .orderByDesc(AiKnowledge::getId));
    }

    default List<AiKnowledge> selectListByStatus(Integer status) {
        return selectList(AiKnowledge::getStatus, status);
    }

}
