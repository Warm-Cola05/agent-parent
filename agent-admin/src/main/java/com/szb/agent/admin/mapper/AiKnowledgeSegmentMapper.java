package com.szb.agent.admin.mapper;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.mybatis.MPJLambdaWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.domain.AiKnowledgeSegment;
import com.szb.agent.admin.controller.admin.vo.knowledge.AiKnowledgeSegmentPageReqVO;
import com.szb.agent.admin.controller.admin.vo.knowledge.AiKnowledgeSegmentProcessRespVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.List;

/**
 * AI 知识库分片 Mapper
 */
@Mapper
public interface AiKnowledgeSegmentMapper extends BaseMapperX<AiKnowledgeSegment> {

    default PageResult<AiKnowledgeSegment> selectPage(AiKnowledgeSegmentPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<AiKnowledgeSegment>()
                .eq(AiKnowledgeSegment::getDocumentId, reqVO.getDocumentId())
                .likeIfPresent(AiKnowledgeSegment::getContent, reqVO.getContent())
                .eqIfPresent(AiKnowledgeSegment::getStatus, reqVO.getStatus())
                .orderByDesc(AiKnowledgeSegment::getId));
    }

    default List<AiKnowledgeSegment> selectListByVectorIds(List<String> vectorIds) {
        return selectList(new LambdaQueryWrapperX<AiKnowledgeSegment>()
                .in(AiKnowledgeSegment::getVectorId, vectorIds)
                .orderByDesc(AiKnowledgeSegment::getId));
    }

    default List<AiKnowledgeSegment> selectListByDocumentId(Long documentId) {
        return selectList(new LambdaQueryWrapperX<AiKnowledgeSegment>()
                .eq(AiKnowledgeSegment::getDocumentId, documentId)
                .orderByDesc(AiKnowledgeSegment::getId));
    }

    default List<AiKnowledgeSegment> selectListByKnowledgeIdAndStatus(Long knowledgeId, Integer status) {
        return selectList(AiKnowledgeSegment::getKnowledgeId, knowledgeId,
                AiKnowledgeSegment::getStatus, status);
    }

    default void updateRetrievalCountIncrByIds(List<Long> ids) {
        update(new LambdaUpdateWrapper<AiKnowledgeSegment>()
                .setSql(" retrieval_count = retrieval_count + 1")
                .in(AiKnowledgeSegment::getId, ids));
    }
    default List<AiKnowledgeSegmentProcessRespVO> selectProcessList(Collection<Long> documentIds) {
        MPJLambdaWrapper<AiKnowledgeSegment> wrapper = new MPJLambdaWrapperX<AiKnowledgeSegment>()
                .selectAs(AiKnowledgeSegment::getDocumentId, AiKnowledgeSegmentProcessRespVO::getDocumentId)
                .selectCount(AiKnowledgeSegment::getId, "count")
                .select("COUNT(CASE WHEN vector_id IS NOT NULL AND vector_id <> '" + AiKnowledgeSegment.VECTOR_ID_EMPTY + "' THEN 1 ELSE NULL END) AS embeddingCount")
                .in(AiKnowledgeSegment::getDocumentId, documentIds)
                .groupBy(AiKnowledgeSegment::getDocumentId);
        return selectJoinList(AiKnowledgeSegmentProcessRespVO.class, wrapper);
    }
}
