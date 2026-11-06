package com.szb.agent.admin.mapper;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.domain.AiKnowledgeDocument;
import com.szb.agent.admin.controller.admin.vo.knowledge.AiKnowledgeDocumentPageReqVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.List;

/**
 * AI 知识库文档 Mapper
 */
@Mapper
public interface AiKnowledgeDocumentMapper extends BaseMapperX<AiKnowledgeDocument> {

    default PageResult<AiKnowledgeDocument> selectPage(AiKnowledgeDocumentPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<AiKnowledgeDocument>()
                .eqIfPresent(AiKnowledgeDocument::getKnowledgeId, reqVO.getKnowledgeId())
                .likeIfPresent(AiKnowledgeDocument::getName, reqVO.getName())
                .orderByDesc(AiKnowledgeDocument::getId));
    }

    default void updateRetrievalCountIncr(Collection<Long> ids) {
        update(new LambdaUpdateWrapper<AiKnowledgeDocument>()
                .setSql(" retrieval_count = retrieval_count + 1")
                .in(AiKnowledgeDocument::getId, ids));
    }

    default List<AiKnowledgeDocument> selectListByStatus(Integer status) {
        return selectList(AiKnowledgeDocument::getStatus, status);
    }

    default List<AiKnowledgeDocument> selectListByKnowledgeId(Long knowledgeId) {
        return selectList(AiKnowledgeDocument::getKnowledgeId, knowledgeId);
    }

}
