#  召回文档重排：接入通义千问 Rerank 模型

在企业级 RAG（检索增强生成）系统中，仅依靠向量相似度检索（向量粗排）召回的数据往往不够精准。由于传统的向量检索使用 **Bi-Encoder** 独立表征模型，无法在检索时计算提问（Query）与文本切片（Chunk）之间的细粒度语义交叉。

为了解决该局限，行业标准的做法是引入**二阶段检索架构（Two-Stage Retrieval）**：利用向量数据库完成首轮海量切片的快速筛选（粗排），紧接着利用基于 **Cross-Encoder** 的重排模型（Rerank Model）对候选集进行精细的相关性二次打分排序（精排）。

本节课我们将深入学习重排模型的底层工作原理，并结合系统底层的模型工厂 [AiModelFactoryImpl.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/AiModelFactoryImpl.java#L140-L153) 与知识检索服务 [AiKnowledgeSegmentServiceImpl.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/service/impl/AiKnowledgeSegmentServiceImpl.java#L415-L426)，解密如何优雅接入通义千问（DashScope）的 `gte-rerank` 重排模型并执行分数硬过滤。

---

## 1. 为什么需要重排？Bi-Encoder vs. Cross-Encoder

重排的核心价值在于通过更强、但计算成本更高昂的模型，对初筛结果进行精细化调整。

| 维度 | 双编码器 (Bi-Encoder / 向量粗排) | 交叉编码器 (Cross-Encoder / Rerank 精排) |
| :--- | :--- | :--- |
| **工作机制** | 分别独立计算 Query 和 Chunks 的 Embedding 向量，最后做简单的余弦相似度夹角计算。 | 将 Query 和 Chunk **拼接为单个长文本**，同时送入单一 Transformer 模型，计算两者每一个词之间的交叉注意力（Cross-Attention）。 |
| **计算复杂度** | \(\mathcal{O}(1)\)（借助向量索引，可从数百万数据中秒级检索）。 | \(\mathcal{O}(N)\) 且单次矩阵乘法开销极高（不适合在大规模数据库中直接比对）。 |
| **逻辑精度** | **中等**。容易被字面接近性或浅层语义带偏，对否定句（“没有买” vs. “买了”）和逻辑强关联（如法律条款）不敏感。 | **极高**。能够深入理解细微的代词指代、转折逻辑、限定条件及段落间的精准论证关系。 |

### 1.1 二阶段检索核心架构

```
     [ 用户原始问题 ]
            │
            ├─────────────────────────────────────────┐
            ▼                                         ▼
   [ 向量库相似度粗筛 ]                             [ Rerank 精排 ]
   使用 Bi-Encoder 模型                             使用 Cross-Encoder
   在海量数据中极速筛选 (Top 20)                    对 Top 20 候选集深度分析
   (低算力，支持百万级)                             (高算力，仅支持小批量)
            │                                         ▲
            └─────────────── 候选切片 ────────────────┘
```

---

## 2. 通义千问 Rerank 模型动态接入实现

阿里通义千问平台提供了目前国内排名前列的开源与商业重排模型（如 `gte-rerank-large`）。

### 2.1 模型工厂动态实例化

在系统的 [AiModelFactoryImpl.java#L140-L153](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/AiModelFactoryImpl.java#L140-L153) 中，我们利用 Spring Cloud AI 的 `DashScopeRerankModel` 封装了动态实例化机制：

```java
    @Override
    public RerankModel getOrCreateRerankModel(AiModel aiModel) {
        String cacheKey = buildClientCacheKey(RerankModel.class,
                aiModel.getId(), aiModel.getName(), aiModel.getModel(), aiModel.getPlatform());
        
        AiPlatformEnum platform = AiPlatformEnum.validatePlatform(aiModel.getPlatform());

        // 🛡️ 根据数据库模型配置，动态装配 DashScopeRerankModel
        return (RerankModel) modelCacheMap.computeIfAbsent(cacheKey, key -> switch (platform) {
            case DASHSCOPE -> buildDashScopeRerankModel(aiModel);
            default -> throw new IllegalArgumentException(StrUtil.format("该平台({})暂不支持重排模型", platform));
        });
    }

    private RerankModel buildDashScopeRerankModel(AiModel aiModel) {
        // 创建通义千问 API 基础客户端
        DashScopeApi dashScopeApi = DashScopeApi.builder().apiKey(aiModel.getApikey()).build();
        
        // 绑定具体的重排模型名称（如 gte-rerank-large）
        return new DashScopeRerankModel(dashScopeApi, DashScopeRerankOptions.builder()
                .withModel(aiModel.getModel()).build());
    }
```

---

## 3. Rerank 重排管道执行与分数硬卡点

获取到激活的 `RerankModel` 后，知识检索服务将在第二阶段触发精排。

### 3.1 管道执行与过滤源码解析

在 [AiKnowledgeSegmentServiceImpl.java#L415-L426](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/service/impl/AiKnowledgeSegmentServiceImpl.java#L415-L426) 中：

```java
        // 5. 🛡️ Rerank 重排序
        // 必须传入用户的原始口语长句提问（Cross-Encoder 重排模型更善于做原始复杂问题与文章段落的相关性精排）
        if (activeRerankModel != null) {
            
            // 发起重排 RPC 请求：传入原始问题、待重排的文档列表，限制最终返回的 TopN (topK)
            RerankResponse rerankResponse = activeRerankModel.call(new RerankRequest(
                    reqVO.getContent(), // 原始提问
                    documents,          // 物理去重后的粗筛切片列表 (已扩大召回 topK * 4)
                    DashScopeRerankOptions.builder().withTopN(topK).build() // 限制精选数量
            ));
            
            // 🛡️ 分数硬卡点与净化过滤：
            // 重排打分通常在 [0, 1] 之间。对于分值低于 similarityThreshold 相似度阈值的文档直接丢弃，
            // 过滤无意义噪音，防止将无关语境塞给大模型导致幻觉产生
            documents = convertList(rerankResponse.getResults(),
                    documentWithScore -> documentWithScore.getScore() >= similarityThreshold
                            ? documentWithScore.getOutput() : null);
        }
```

---

## 4. 生产环境 Rerank 性能与鲁棒性最佳实践

1. **粗筛候选集放大系数（RERANK_RETRIEVAL_FACTOR）**：
   * **原理**：因为第一阶段向量粗排可能漏掉相关段落，通常会将粗排的 TopK 放大 `3~4` 倍（如最终需要 5 个片段，粗排则拉取 20 个）。这样既能保证精排阶段有足够多样化的样本，又不会因样本过多导致重排 API 接口耗时飙升。
2. **三方 API 故障安全降级（Fault Tolerance）**：
   * **鲁棒性要求**：外部重排 API 服务可能因为限流（Rate Limit）或连接超时而失败。
   * **对策**：重排逻辑必须包含在 `if (activeRerankModel != null)` 块中。如果 Rerank 接口挂了，系统应当抛出警报或捕获异常，并且**直接跳过重排步骤，默认将向量粗排的 `documents` 原序返回**。本系统通过该容灾架构，保证了检索链路的高可用。

---

