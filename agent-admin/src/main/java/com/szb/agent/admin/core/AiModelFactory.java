package com.szb.agent.admin.core;

import com.szb.agent.admin.domain.AiModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.Map;

public interface AiModelFactory {

    /**
     * 基于指定配置，获得 ChatModel 对象
     * <p>
     * 如果不存在，则进行创建
     *
     * @param aiModel 模型
     * @return ChatModel 对象
     */
    ChatModel getOrCreateChatModel(AiModel aiModel);

    /**
     * 基于指定配置，获得 EmbeddingModel 对象
     * <p>
     * 如果不存在，则进行创建
     *
     * @param aiModel 模型
     * @return ChatModel 对象
     */
    EmbeddingModel getOrCreateEmbeddingModel(AiModel aiModel);

    /**
     * 基于指定配置，获得 VectorStore 对象
     * <p>
     * 如果不存在，则进行创建
     *
     * @param type           向量存储类型
     * @param embeddingModel 向量模型
     * @param metadataFields 元数据字段
     * @return VectorStore 对象
     */
    VectorStore getOrCreateVectorStore(Class<? extends VectorStore> type,
                                       EmbeddingModel embeddingModel,
                                       Map<String, Class<?>> metadataFields);

    /**
     * 基于指定配置，获得 RerankModel 对象
     * <p>
     * 如果不存在，则进行创建
     *
     * @param aiModel 模型
     * @return RerankModel 对象
     */
    com.alibaba.cloud.ai.model.RerankModel getOrCreateRerankModel(AiModel aiModel);

    /**
     * 当模型配置更新或删除时，主动注销对应的底层 API 客户端单例缓存
     *
     * @param modelId 模型主键 ID
     */
    void evictModelCache(Long modelId);
}
