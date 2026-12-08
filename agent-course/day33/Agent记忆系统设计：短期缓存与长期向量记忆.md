# Agent 记忆系统设计：短期缓存与长期向量记忆

在多轮对话中，如果智能体（Agent）没有记忆系统，那么每一次大模型调用都是完全无状态的（Stateless）。用户在上一轮说的话，模型在这一轮就会彻底遗忘，这使得智能体无法完成连续的上下文推理与长周期的话题追踪。

本节课我们将深入学习智能体中经典的**三层混合记忆架构（Hybrid Memory Architecture）**。结合平台底层的 Redis 缓存操作与 Qdrant 长期向量记忆服务 [AiVectorMemoryServiceImpl.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/agent/admin/service/impl/AiVectorMemoryServiceImpl.java)，解密短期滑动窗口的缓存读写逻辑，以及如何通过异步线程池实现问答对的长期记忆转化与向量化提取。

---

## 1. 智能体三层混合记忆架构设计

为了同时平衡“高响应速度”、“精确历史追溯”与“海量跨时间语义唤醒”，工业级 Agent 通常会设计一套**三层记忆体系**：

| 记忆层级 | 存储介质 | 召回机制 | 生命周期 / TTL | 核心作用与定位 |
| :--- | :--- | :--- | :--- | :--- |
| **短期记忆** | Redis Caching | 由问答服务直接读取，作为 Prompt 历史上下文喂给 LLM。 | 滑动窗口限制（最近数轮，1小时 TTL） | 保持当前对话的即时上下文连贯性，支持代词指代（如“刚才那个”、“它”）。 |
| **中短期冷数据** | MySQL 数据库 | 由大模型自主选择调用 `DbHistoryMemoryTool` 模糊检索或分页召回。 | 持久化永久存盘 | 用于精确调阅历史问答明细，防止核心记录丢失。 |
| **长期语义记忆** | Qdrant 向量库 | 由大模型自主选择调用 `VectorHistoryMemoryTool` 进行相似度检索召回。 | 异步提取，永久保留 | 基于主题或语义关联唤醒历史记忆（如：“我去年问过你关于劳动法赔偿的事，当时你怎么说的？”）。 |

---

## 2. 短期记忆的 Redis 缓存与滑动窗口机制

为了避免随着对话轮次增加，Prompt 长度无限增长导致大模型“爆舱”（超出 Token 限制），短期记忆必须采用**滑动窗口（Sliding Window）**机制进行裁剪。

### 2.1 滑动窗口与缓存读写实现

在系统的 [AiChatMessageServiceImpl.java#L137-L172](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/service/impl/AiChatMessageServiceImpl.java#L137-L172) 中，短期记忆采用 Cache-Aside 缓存模式：

```java
    // 1. 获取短期缓存记忆
    private List<AiChatMessage> getShortTermHistory(Long conversationId, int maxContexts) {
        String redisKey = "chat:history:" + conversationId;
        String json = stringRedisTemplate.opsForValue().get(redisKey);
        List<AiChatMessage> historyMessages;

        if (StrUtil.isNotBlank(json)) {
            // 命中：直接反序列化读取，避免 MySQL 压力
            historyMessages = readListValue(json, AiChatMessage.class);
            log.info("[Redis] 命中短期记忆缓存, key: {}, 消息数量: {}", redisKey, historyMessages.size());
        } else {
            // 未命中：回源 MySQL 读取历史对话
            log.info("[Redis] 短期记忆未命中，从 MySQL 加载历史对话, conversationId: {}", conversationId);
            historyMessages = chatMessageMapper.selectListByConversationId(conversationId);
            
            // 🛡️ 滑动窗口裁剪逻辑：
            // 因为每轮对话由 1 个 USER 和 1 个 ASSISTANT 组成，
            // 故滑动窗口的物理消息限制数为：maxContexts * 2
            int limit = maxContexts * 2;
            if (historyMessages.size() > limit) {
                historyMessages = historyMessages.subList(historyMessages.size() - limit, historyMessages.size());
            }
            // 写入 Redis 缓存，TTL 限制为 1 小时，防止死缓存常驻占用 Redis 内存
            stringRedisTemplate.opsForValue().set(redisKey, writeValueAsString(historyMessages), 1, TimeUnit.HOURS);
        }
        return historyMessages;
    }

    // 2. 追加短期缓存记忆
    private void appendToShortTermHistory(Long conversationId, AiChatMessage msg, int maxContexts) {
        String redisKey = "chat:history:" + conversationId;
        String json = stringRedisTemplate.opsForValue().get(redisKey);
        List<AiChatMessage> historyMessages;
        
        if (StrUtil.isNotBlank(json)) {
            historyMessages = readListValue(json, AiChatMessage.class);
        } else {
            historyMessages = chatMessageMapper.selectListByConversationId(conversationId);
        }
        
        // 追加新消息并执行滑动窗口截断，只保留最近 limit 轮
        historyMessages.add(msg);
        int limit = maxContexts * 2;
        if (historyMessages.size() > limit) {
            historyMessages = historyMessages.subList(historyMessages.size() - limit, historyMessages.size());
        }
        stringRedisTemplate.opsForValue().set(redisKey, writeValueAsString(historyMessages), 1, TimeUnit.HOURS);
        log.info("[Redis] 追加短期记忆缓存成功, key: {}, 当前缓存数量: {}", redisKey, historyMessages.size());
    }
```

---

## 3. 长期记忆的异步向量化抽取

与短期记忆不同，长期记忆存储的是“对答语义的提炼”。
* **痛点**：利用 Embedding 向量化模型生成向量，并建立 Qdrant 索引，通常需要耗时 300ms ~ 1s。如果放在主线程同步执行，会导致问答接口严重卡顿，破坏打字机流式响应体验。
* **解决方案**：利用 Spring **异步线程池（`@Async`）** 开启旁路异步执行，使问答流可以零延迟返回，长期记忆数据在后台悄悄向量化并入库。

### 3.1 异步向量记忆写入服务剖析

我们来精读系统底层的长期向量记忆实现类 [AiVectorMemoryServiceImpl.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/service/impl/AiVectorMemoryServiceImpl.java)：

```java
@Slf4j
@Service
public class AiVectorMemoryServiceImpl implements AiVectorMemoryService {

    @Resource
    private AiModelService modelService;

    // 1. 🛡️ 核心防线：声明异步执行，移出 HTTP 主线程
    @Async
    @Override
    public void asyncVectorizeChatPair(AiChatMessage userMessage, AiChatMessage assistantMessage) {
        // 校验是否存在所绑定的模型 ID
        Long embeddingModelId = assistantMessage.getEmbeddingModelId();
        if (embeddingModelId == null) {
            return;
        }

        try {
            // 2. 动态创建或获取该模型对应的 QdrantVectorStore 实例
            VectorStore vectorStore = modelService.getOrCreateVectorStore(embeddingModelId, METADATA_TYPES);

            // 3. 将 USER 提问与 ASSISTANT 回答拼装成一个统一的“问答对语义片段”
            // 这符合检索规律：用户在未来提问类似问题时，能够同时召回提问与当时的得体回答
            String combineText = String.format("User: %s\nAssistant: %s", 
                    userMessage.getContent(), 
                    assistantMessage.getContent()
            );

            // 4. 🛡️ 组装隔离元数据并对齐类型为 String (Qdrant 限制)
            Document document = new Document(combineText);
            document.getMetadata().put(METADATA_CONVERSATION_ID, userMessage.getConversationId().toString());

            // 5. 提交向量数据库自动计算 Embedding 向量并物理索引
            vectorStore.add(List.of(document));
            log.info("[向量记忆] 成功为会话: {} 异步向量化并存入 Qdrant 记忆数据库", userMessage.getConversationId());
            
        } catch (Exception e) {
            // 捕捉异常，防异步线程崩溃影响主系统
            log.error("[向量记忆] 异步向量化对话失败, 关联会话ID: {}", userMessage.getConversationId(), e);
        }
    }
}
```

---
