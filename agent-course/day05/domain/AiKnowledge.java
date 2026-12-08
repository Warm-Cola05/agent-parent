package com.szb.agent.admin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.common.pojo.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;

/**
 * RAG 知识库
 */
@Data
@AllArgsConstructor
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName(value = "ai_knowledge", autoResultMap = true)
public class AiKnowledge extends BaseEntity {

    /**
     * 编号
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 知识库业务唯一编码
     */
    private String code;
    /**
     * 知识库名称
     */
    private String name;
    /**
     * 知识库描述
     */
    private String description;
    /**
     * 向量模型编号
     * <p>
     * 关联 {@link AiModel#getId()}
     */
    private Long embeddingModelId;
    /**
     * 模型标识
     * <p>
     * 冗余 {@link AiModel#getModel()}
     */
    private String embeddingModel;
    /**
     * topK
     */
    private Integer topK;
    /**
     * 相似度阈值（余弦相似度算法[-1, 1]，0.7～1：高度相关）
     */
    private Double similarityThreshold;
    /**
     * 状态
     * <p>
     * 枚举 {@link CommonStatusEnum}
     */
    private Integer status;

}
