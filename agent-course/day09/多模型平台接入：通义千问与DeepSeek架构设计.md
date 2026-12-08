# 多模型平台接入：通义千问与DeepSeek架构设计 (策略模式)

在工业级智能体（Agent）平台中，系统往往需要同时接入多个大模型供应商（如阿里云百炼平台、DeepSeek、智谱AI 等），并且能够根据用户的配置或数据库中的记录**动态创建、缓存、热刷新与切换**不同的模型客户端。

如果仅仅依赖 Spring Boot 的 `application.yaml` 静态配置文件，模型连接参数在启动后就被死死卡住，无法实现 SaaS 场景下用户自定义 API Key、动态路由或是模型的在线热拔插。

本节课我们将深入学习平台底层的**动态多模型策略装配架构（Provider Pattern）**，剖析如何通过策略模式消除 Switch-Case 硬编码，满足设计模式中的**开闭原则（OCP）**，并完整剖析核心代码 [ChatModelProvider.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/provider/ChatModelProvider.java) 与 [AiModelFactoryImpl.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/AiModelFactoryImpl.java) 的底层实现。

---

## 1. 动态多模型平台接入的架构设计

为了实现模型客户端的“按需动态创建”、“零修改拓展新厂商”以及“多线程安全共享”，系统引入了 **工厂模式（Factory Pattern） + 策略模式（Strategy Pattern）** 并结合了 **本地并发单例缓存（ConcurrentHashMap Cache）**。

### 1.1 策略解耦架构图

在新的架构设计中，工厂类 `AiModelFactoryImpl` 不再包含具体的模型构建硬编码分支，而是持有所有策略提供者组件的列表 `List<ChatModelProvider>`：

```
+-------------------------------------------------------------+
|                     AiModelService (业务服务层)               |
+-------------------------------------------------------------+
                               | 获得 ChatModel
                               v
+-------------------------------------------------------------+
|                   AiModelFactoryImpl (工厂)                  |
| 1. 根据 modelId 在 ConcurrentHashMap 缓存池中检索            |
| 2. 未命中缓存，则遍历 chatModelProviders.stream()              |
+-------------------------------------------------------------+
                               | 匹配 platform (supports)
        +----------------------+----------------------+
        |                                             |
        v                                             v
+-------------------------------+   +-------------------------------+
| DashScopeChatModelProvider    |   | DeepSeekChatModelProvider     |
| (阿里通义千问 Qwen 组装策略)     |   | (DeepSeek 大模型组装策略)       |
+-------------------------------+   +-------------------------------+
```

### 1.2 核心设计要点
1. **策略解耦与零侵入扩展（OCP原则）**：每当需要接入一个新的 AI 平台（如 OpenAI、Ollama、Minimax 等），开发人员**完全不需要修改工厂类**，只需新增一个实现 `ChatModelProvider` 接口的 Spring `@Component` 策略组件即可。
2. **内存缓存与手动热注销（`evictModelCache`）**：使用 `ConcurrentHashMap` 缓存已实例化的客户端。当管理员在后台修改 API Key 或温度参数时，触发注销钩子删除缓存，下一次调用将自动加载最新参数，实现热更新。
3. **工具调度（Tool Calling）依赖注入**：在各个策略组件构造时注入 `ToolCallingManager`，使得生成的 `ChatModel` 具备自动调度被 `@Tool` 修饰的方法的能力。

---

## 2. 策略模式接口定义与各厂商策略实现

我们在 `com.szb.agent.admin.core.provider` 包下定义了策略接口及各个平台的物理策略实现组件。

### 2.1 策略接口定义 `ChatModelProvider.java`

以下是 [ChatModelProvider.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/provider/ChatModelProvider.java) 的**完整源代码（一行不漏）**：

```java
package com.szb.agent.admin.core.provider;

import com.szb.agent.admin.common.enums.AiPlatformEnum;
import com.szb.agent.admin.domain.AiModel;
import org.springframework.ai.chat.model.ChatModel;

/**
 * ChatModel 模型策略构建接口 (消灭 Switch-Case 违背 OCP)
 */
public interface ChatModelProvider {

    /**
     * 判断当前 Provider 是否支持指定的 AI 平台类型
     */
    boolean supports(AiPlatformEnum platform);

    /**
     * 构建具体的 Spring AI ChatModel 客户端实例
     */
    ChatModel buildChatModel(AiModel aiModel);

}
```

---

### 2.2 阿里通义千问策略实现 `DashScopeChatModelProvider.java`

以下是 [DashScopeChatModelProvider.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/provider/DashScopeChatModelProvider.java) 的**完整源代码（一行不漏）**：

```java
package com.szb.agent.admin.core.provider;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.szb.agent.admin.common.enums.AiPlatformEnum;
import com.szb.agent.admin.domain.AiModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.stereotype.Component;

/**
 * 阿里通义千问 (DashScope) 模型策略构建实现
 */
@Component
public class DashScopeChatModelProvider implements ChatModelProvider {

    private final ToolCallingManager toolCallingManager;

    public DashScopeChatModelProvider(ToolCallingManager toolCallingManager) {
        this.toolCallingManager = toolCallingManager;
    }

    @Override
    public boolean supports(AiPlatformEnum platform) {
        return platform == AiPlatformEnum.DASHSCOPE;
    }

    @Override
    public ChatModel buildChatModel(AiModel aiModel) {
        DashScopeApi dashScopeApi = DashScopeApi.builder().apiKey(aiModel.getApikey()).build();
        DashScopeChatOptions chatOptions = DashScopeChatOptions.builder()
                .model(aiModel.getModel())
                .temperature(aiModel.getTemperature())
                .build();

        return DashScopeChatModel.builder()
                .dashScopeApi(dashScopeApi)
                .defaultOptions(chatOptions)
                .toolCallingManager(toolCallingManager)
                .build();
    }
}
```

---

### 2.3 DeepSeek 策略实现 `DeepSeekChatModelProvider.java`

以下是 [DeepSeekChatModelProvider.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/provider/DeepSeekChatModelProvider.java) 的**完整源代码（一行不漏）**：

```java
package com.szb.agent.admin.core.provider;

import com.szb.agent.admin.common.enums.AiPlatformEnum;
import com.szb.agent.admin.domain.AiModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.deepseek.DeepSeekChatModel;
import org.springframework.ai.deepseek.DeepSeekChatOptions;
import org.springframework.ai.deepseek.api.DeepSeekApi;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.stereotype.Component;

/**
 * DeepSeek 模型策略构建实现
 */
@Component
public class DeepSeekChatModelProvider implements ChatModelProvider {

    private final ToolCallingManager toolCallingManager;

    public DeepSeekChatModelProvider(ToolCallingManager toolCallingManager) {
        this.toolCallingManager = toolCallingManager;
    }

    @Override
    public boolean supports(AiPlatformEnum platform) {
        return platform == AiPlatformEnum.DEEP_SEEK;
    }

    @Override
    public ChatModel buildChatModel(AiModel aiModel) {
        DeepSeekApi deepSeekApi = DeepSeekApi.builder().apiKey(aiModel.getApikey()).build();
        DeepSeekChatOptions chatOptions = DeepSeekChatOptions.builder()
                .model(aiModel.getModel())
                .temperature(aiModel.getTemperature())
                .build();

        return DeepSeekChatModel.builder()
                .deepSeekApi(deepSeekApi)
                .defaultOptions(chatOptions)
                .toolCallingManager(toolCallingManager)
                .build();
    }
}
```

---

## 3. AI 模型工厂接口与动态装配核心实现

系统核心工厂接口定义在 [AiModelFactory.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/AiModelFactory.java) 中，其物理实现类为 [AiModelFactoryImpl.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/AiModelFactoryImpl.java)。

### 3.1 模型工厂接口定义 `AiModelFactory.java`

以下是 [AiModelFactory.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/AiModelFactory.java) 的**完整源代码（一行不漏）**：

```java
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
```

---

### 3.2 模型工厂实现类 `AiModelFactoryImpl.java`

以下是 [AiModelFactoryImpl.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/AiModelFactoryImpl.java) 的**完整源代码（一行不漏）**：

```java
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
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.observation.DefaultVectorStoreObservationConvention;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationConvention;
import org.springframework.ai.vectorstore.qdrant.QdrantVectorStore;
import org.springframework.ai.vectorstore.qdrant.autoconfigure.QdrantVectorStoreAutoConfiguration;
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
        QdrantVectorStoreAutoConfiguration configuration = new QdrantVectorStoreAutoConfiguration();
        QdrantVectorStoreProperties properties = SpringUtil.getBean(QdrantVectorStoreProperties.class);
        // 参考 QdrantVectorStoreAutoConfiguration 实现，创建 QdrantClient 对象
        QdrantGrpcClient.Builder grpcClientBuilder = QdrantGrpcClient.newBuilder(
                properties.getHost(), properties.getPort(), properties.isUseTls());
        if (StrUtil.isNotEmpty(properties.getApiKey())) {
            grpcClientBuilder.withApiKey(properties.getApiKey());
        }
        QdrantClient qdrantClient = new QdrantClient(grpcClientBuilder.build());
        // 创建 QdrantVectorStore 对象
        QdrantVectorStore vectorStore = configuration.vectorStore(embeddingModel, properties, qdrantClient,
                getObservationRegistry(), getCustomObservationConvention(), getBatchingStrategy());
        // 初始化索引
        vectorStore.afterPropertiesSet();
        return vectorStore;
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
```

---

## 4. 深度拓展：核心工程细节与优化策略

### 4.1 开闭原则（OCP）与解耦策略设计
在重构后的代码中：
* `AiModelFactoryImpl` 在构造时接收 `List<ChatModelProvider> chatModelProviders`（借助 Spring 自动搜集 IOC 容器中所有实现了该接口的 Component）。
* `getOrCreateChatModel` 使用响应式流 `stream().filter(p -> p.supports(platform)).findFirst()` 动态寻优策略。
* **业务收益**：系统新增厂商接入时（例如新增 OpenAI、Ollama 或智谱 Chat），只需创建一个新的组件类并添加 `@Component`，**无需修改 `AiModelFactoryImpl` 任何一行代码**。

### 4.2 模型热更新与单例缓存注销 (`evictModelCache`)
* **设计理由**：为了避免每次 API 请求都新建连接对象带来的巨大性能开销，系统在内存中使用 `ConcurrentHashMap` 缓存客户端实例。
* **热更新解法**：当管理员在后台修改了 API Key、调整了模型型号或删除了模型记录时，`AiModelServiceImpl.updateModel` / `deleteModel` 会主动调用 `modelFactory.evictModelCache(id)`，精准注销关联的旧客户端，确保下次调用拉起新配置。

### 4.3 动态工具注入机制 (`ToolCallingManager`)
在 `DashScopeChatModelProvider` 和 `DeepSeekChatModelProvider` 的构造方法中，通过构造注入了容器中的 `ToolCallingManager`：
* **核心作用**：当大模型向后端发送工具调用（Function Calling）指令时，`ToolCallingManager` 能够捕获信号并自动寻找带有 `@Tool` 注解的方法完成真实逻辑调用。

### 4.4 向量数据库热装配与批处理优化
* **索引初始化**：在 `buildQdrantVectorStore` 中调用 `vectorStore.afterPropertiesSet()`，自动检测并在向量数据库上创建指定维度的 Collection 索引。
* **分片合并发送**：结合 `TokenCountBatchingStrategy` 在 Batch 策略下合并多段落向量切片请求，将 IO 次数降低数十倍。
