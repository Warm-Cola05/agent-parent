package com.szb.agent.admin.core;

import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.embedding.DashScopeEmbeddingModel;
import com.alibaba.cloud.ai.dashscope.embedding.DashScopeEmbeddingOptions;
import com.alibaba.cloud.ai.dashscope.rerank.DashScopeRerankModel;
import com.alibaba.cloud.ai.model.RerankModel;
import com.szb.agent.admin.common.enums.AiPlatformEnum;
import com.szb.agent.admin.domain.AiModel;
import io.micrometer.observation.ObservationRegistry;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.QdrantGrpcClient;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.embedding.BatchingStrategy;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.TokenCountBatchingStrategy;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.observation.DefaultVectorStoreObservationConvention;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationConvention;
import org.springframework.ai.vectorstore.qdrant.QdrantVectorStore;
import org.springframework.ai.vectorstore.qdrant.autoconfigure.QdrantVectorStoreProperties;
import org.springframework.ai.zhipuai.ZhiPuAiEmbeddingModel;
import org.springframework.ai.zhipuai.ZhiPuAiEmbeddingOptions;
import org.springframework.ai.zhipuai.api.ZhiPuAiApi;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.lang.NonNull;

import com.szb.agent.admin.core.provider.ChatModelProvider;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
public class AiModelFactoryImpl implements AiModelFactory {

    /**
     * 模型底层 API 客户端单例本地缓存池
     */
    private final Map<String, Object> modelCacheMap = new ConcurrentHashMap<>();

    /**
     * 自动注入的所有 ChatModel 策略构建 Provider 实例
     */
    private final List<ChatModelProvider> chatModelProviders;

    public AiModelFactoryImpl(List<ChatModelProvider> chatModelProviders) {
        this.chatModelProviders = chatModelProviders;
    }

    @Override
    public ChatModel getOrCreateChatModel(AiModel aiModel) {
        String cacheKey = buildClientCacheKey(ChatModel.class,
                aiModel.getId(),
                aiModel.getName(),
                aiModel.getModel(),
                aiModel.getPlatform());
        AiPlatformEnum platform = AiPlatformEnum.validatePlatform(aiModel.getPlatform());

        return (ChatModel) modelCacheMap.computeIfAbsent(cacheKey, key ->
                chatModelProviders.stream()
                        .filter(provider -> provider.supports(platform))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException(StrUtil.format("暂不支持该 ChatModel 平台({})", platform)))
                        .buildChatModel(aiModel)
        );
    }

    @Override
    public EmbeddingModel getOrCreateEmbeddingModel(AiModel aiModel) {
        String cacheKey = buildClientCacheKey(EmbeddingModel.class,
                aiModel.getId(),
                aiModel.getName(),
                aiModel.getModel(),
                aiModel.getPlatform());
        AiPlatformEnum platform = AiPlatformEnum.validatePlatform(aiModel.getPlatform());

        return (EmbeddingModel) modelCacheMap.computeIfAbsent(cacheKey, key -> switch (platform) {
            case DASHSCOPE -> buildDashScopeEmbeddingModel(aiModel);
            case ZHI_PU -> buildZhiPuEmbeddingModel(aiModel);
            default -> throw new IllegalArgumentException(StrUtil.format("未知平台({})", platform));
        });
    }

    private EmbeddingModel buildZhiPuEmbeddingModel(AiModel aiModel) {
        ZhiPuAiApi zhiPuAiApi = ZhiPuAiApi.builder().apiKey(aiModel.getApikey()).build();
        ZhiPuAiEmbeddingOptions zhiPuAiEmbeddingOptions = ZhiPuAiEmbeddingOptions.builder()
                .model(aiModel.getModel())
                .build();
        return new ZhiPuAiEmbeddingModel(zhiPuAiApi, MetadataMode.EMBED, zhiPuAiEmbeddingOptions);
    }

    private EmbeddingModel buildDashScopeEmbeddingModel(AiModel aiModel) {
        DashScopeApi dashScopeApi = DashScopeApi.builder().apiKey(aiModel.getApikey()).build();
        DashScopeEmbeddingOptions dashScopeEmbeddingOptions = DashScopeEmbeddingOptions.builder()
                .model(aiModel.getModel()).build();
        return new DashScopeEmbeddingModel(dashScopeApi, MetadataMode.EMBED, dashScopeEmbeddingOptions);
    }

    @Override
    public VectorStore getOrCreateVectorStore(Class<? extends VectorStore> type, EmbeddingModel embeddingModel, Map<String, Class<?>> metadataFields) {
        String cacheKey = buildClientCacheKey(VectorStore.class, embeddingModel, type);

        return (VectorStore) modelCacheMap.computeIfAbsent(cacheKey, key -> {
            if (type == QdrantVectorStore.class) {
                return buildQdrantVectorStore(embeddingModel);
            }
            //todo 后续扩展
            throw new IllegalArgumentException(StrUtil.format("未知类型({})", type));
        });
    }

    @SneakyThrows
    private VectorStore buildQdrantVectorStore(EmbeddingModel embeddingModel) {
        QdrantVectorStoreProperties properties = SpringUtil.getBean(QdrantVectorStoreProperties.class);
        QdrantGrpcClient.Builder grpcClientBuilder = QdrantGrpcClient.newBuilder(
                properties.getHost(),
                properties.getPort(),
                properties.isUseTls());
        if (StrUtil.isNotEmpty(properties.getApiKey())) {
            grpcClientBuilder.withApiKey(properties.getApiKey());
        }
        QdrantClient qdrantClient = new QdrantClient(grpcClientBuilder.build());

        String collectionName = StrUtil.blankToDefault(properties.getCollectionName(), "knowledge_segment");
        return QdrantVectorStore.builder(qdrantClient, embeddingModel)
                .collectionName(collectionName)
                .initializeSchema(properties.isInitializeSchema())
                .batchingStrategy(new TokenCountBatchingStrategy())
                .build();
    }

    @Override
    public RerankModel getOrCreateRerankModel(AiModel aiModel) {
        String cacheKey = buildClientCacheKey(RerankModel.class,
                aiModel.getId(),
                aiModel.getName(),
                aiModel.getModel(),
                aiModel.getPlatform());
        AiPlatformEnum platform = AiPlatformEnum.validatePlatform(aiModel.getPlatform());

        return (RerankModel) modelCacheMap.computeIfAbsent(cacheKey, key -> switch (platform) {
            case DASHSCOPE -> buildDashScopeRerankModel(aiModel);
            default -> throw new IllegalArgumentException(StrUtil.format("该平台({})暂不支持重排模型", platform));
        });
    }

    private RerankModel buildDashScopeRerankModel(AiModel aiModel) {
        DashScopeApi dashScopeApi = DashScopeApi.builder().apiKey(aiModel.getApikey()).build();
        return new DashScopeRerankModel(dashScopeApi);
    }

    @Override
    public void evictModelCache(Long modelId) {
        if (modelId == null) {
            return;
        }
        modelCacheMap.keySet().removeIf(key -> key.contains("#" + modelId + "_") || key.contains("#" + modelId));
        log.info("[evictModelCache][以成功清理模型(ID:{})对应的 API 客户端缓存]", modelId);
    }

    private static String buildClientCacheKey(Class<?> clazz, Object... params) {
        if (ArrayUtil.isEmpty(params)) {
            return clazz.getName();
        }
        return StrUtil.format("{}#{}", clazz.getName(), ArrayUtil.join(params, "_"));
    }

    /**
     * 链路监控埋点，用于记录向量新增、查询耗时、异常，对接 SkyWalking/Prometheus
     *
     * @return ObjectProvider
     */
    private static ObjectProvider<ObservationRegistry> getObservationRegistry() {
        return new ObjectProvider<>() {
            @Override
            public @NonNull ObservationRegistry getObject() throws BeansException {
                try {
                    return SpringUtil.getBean(ObservationRegistry.class);
                } catch (Exception e) {
                    return io.micrometer.observation.ObservationRegistry.NOOP;
                }
            }
        };
    }

    /**
     * 自定义监控日志格式、指标命名，没有自定义实现则传 null 使用默认规则
     *
     * @return ObjectProvider
     */
    private static ObjectProvider<VectorStoreObservationConvention> getCustomObservationConvention() {
        return new ObjectProvider<>() {
            @Override
            public @NonNull VectorStoreObservationConvention getObject() throws BeansException {
                return new DefaultVectorStoreObservationConvention();
            }
        };
    }

    /**
     * 批量写入策略：批量插入知识库切片时合并请求，减少 IO，提升入库性能
     *
     * @return BatchingStrategy
     */
    private static BatchingStrategy getBatchingStrategy() {
        try {
            return SpringUtil.getBean(BatchingStrategy.class);
        } catch (Exception e) {
            log.warn("BatchingStrategy bean not found in Spring context, falling back to default TokenCountBatchingStrategy.");
            return new org.springframework.ai.embedding.TokenCountBatchingStrategy();
        }
    }

}
