# D 完备的 RAG 知识库问答流闭环整合

在前几天的学习中，我们分别拆解并开发了 RAG 的各个子模块：分段切片、向量库写入、双向对齐召回、提问意图重写、Cross-Encoder 重排精排、网络实时搜索工具以及冷热历史记忆。

本节课我们将迎来**大聚合**——探讨如何将这些松耦合的核心能力，无缝集成并聚合成一条**生产级完备的 RAG 知识库问答流闭环**。我们将结合系统核心消息服务 [AiChatMessageServiceImpl.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/service/impl/AiChatMessageServiceImpl.java#L190-L437) 源码，深入解密同步与流式（SSE）双通道设计、流式分片状态控制（CAS 与原子引用缓存）以及基于 Reactive 响应式生命周期的持久化与容灾机制。

---

## 1. 完备的 RAG 问答流闭环架构拓扑

在生产环境中，一条完备的 RAG 问答流不仅仅是“检索文档后丢给模型”，而是一个贯穿“鉴权 ➔ 粗排召回 ➔ 实时搜索 ➔ Prompt 融合 ➔ 响应式流输出 ➔ 异步持久化记忆”的复杂状态机：

```
                    [ 核心问答请求 (ChatMessageSendReqVO) ]
                                      │
                                      ▼
                        ┌──────────────────────────┐
                        │  步骤 1：会话所有权安全校验  │
                        └─────────────┬────────────┘
                                      ▼
                        ┌──────────────────────────┐
                        │  步骤 2：读 Redis 短期记忆 │ (historyMessages)
                        └─────────────┬────────────┘
                                      ▼
                  ┌───────────────────┴───────────────────┐
                  ▼ (并行支路一)                           ▼ (并行支路二)
      ┌─────────────────────────┐             ┌─────────────────────────┐
      │ 步骤 3.1：RAG 意图重写    │             │ 步骤 3.2：联网搜索      │
      │ ➔ 粗排召回 ➔ 去重 ➔ 重排 │             │ (BoCha API 并行调用)     │
      │ ➔ MySQL 关联 ➔ 热度累加 │             │                         │
      └─────────────────────────┘             └─────────────────────────┘
                  │                                       │
                  └───────────────────┬───────────────────┘
                                      ▼
                        ┌──────────────────────────┐
                        │ 步骤 4：XML 标签 Grounding │ (buildPrompt)
                        │     组装上下文 Prompt     │
                        └─────────────┬────────────┘
                                      ▼
                        ┌──────────────────────────┐
                        │ 步骤 5：Spring AI 模型调用│ (同步 call / 响应式 stream)
                        └─────────────┬────────────┘
                                      ▼
                  ┌───────────────────┴───────────────────┐
                  ▼ (信道一：同步)                         ▼ (信道二：Reactive 流)
      ┌─────────────────────────┐             ┌─────────────────────────┐
      │   全量响应，直接持久化    │             │ SSE 分片推送 (Flux)     │
      │   MySQL 并保存短期记忆    │             │ * 🛡️ 首次分片：注入 RAG   │
      │                         │             │     和网页元数据 (CAS)   │
      └─────────────────────────┘             │ * 🛡️ 正常结束：落盘更新  │
                                              │ * 🛡️ 中断取消：物理擦除  │
                                              └─────────────────────────┘
                                                          │
                                                          ▼
                                              ┌─────────────────────────┐
                                              │ 步骤 6：异步向量化提取  │
                                              │ 存入 Qdrant 长期语义记忆│
                                              └─────────────────────────┘
```

---

## 2. 同步与流式双信道集成设计

为了支持不同前端应用场景，系统提供了同步阻塞（`sendMessage`）与流式非阻塞（`sendMessageStream`）两种接口模式。

### 2.1 同步阻塞问答信道

在 [AiChatMessageServiceImpl.java#L190](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/service/impl/AiChatMessageServiceImpl.java#L190) 中，同步方法在第一阶段直接整合了知识库与联网搜索数据，并在大模型全量生成后执行持久化更新：

```java
    @Override
    public AiChatMessageSendRespVO sendMessage(AiChatMessageSendReqVO sendReqVO, Long userId) {
        // 1. 安全校验会话所有权
        AiChatConversation conversation = chatConversationService.validateChatConversationExists(sendReqVO.getConversationId());
        if (ObjUtil.notEqual(conversation.getUserId(), userId)) {
            throw exception(CHAT_CONVERSATION_NOT_EXISTS);
        }
        
        // 2. 捞取 Redis 缓存的短期会话历史消息
        int maxContexts = conversation.getMaxContexts() != null ? conversation.getMaxContexts() : 10;
        List<AiChatMessage> historyMessages = getShortTermHistory(conversation.getId(), maxContexts);

        // 3. 执行高级 RAG 知识检索（包含意图重写与重排）与联网搜索调用
        List<AiKnowledgeSegmentSearchRespVO> knowledgeSegments = recallKnowledgeSegment(sendReqVO.getContent(), conversation);
        AiWebSearchResponse webSearchResponse = Boolean.TRUE.equals(sendReqVO.getUseSearch()) && webSearchClient != null 
                ? webSearchClient.search(new AiWebSearchRequest().setQuery(sendReqVO.getContent()).setSummary(true).setCount(WEB_SEARCH_COUNT)) 
                : null;

        // 4. 初始化 MySQL 对话记录，并构建上下文 Prompt
        AiChatMessage userMessage = createChatMessage(conversation.getId(), null, model, userId, conversation.getRoleId(), MessageType.USER, sendReqVO.getContent(), ...);
        AiChatMessage assistantMessage = createChatMessage(conversation.getId(), userMessage.getId(), model, userId, conversation.getRoleId(), MessageType.ASSISTANT, "", ...);
        Prompt prompt = buildPrompt(conversation, historyMessages, knowledgeSegments, webSearchResponse, model, sendReqVO);
        
        // 5. 同步阻塞调用并等待结果返回
        ChatResponse chatResponse = chatModel.call(prompt);
        
        // 6. 持久化数据，更新短期记忆缓存，并异步向量化对答写入长期记忆
        String newContent = AiUtils.getChatResponseContent(chatResponse);
        chatMessageMapper.updateById(new AiChatMessage().setId(assistantMessage.getId()).setContent(newContent));
        appendToShortTermHistory(conversation.getId(), userMessage, maxContexts);
        appendToShortTermHistory(conversation.getId(), assistantMessage, maxContexts);
        vectorMemoryService.asyncVectorizeChatPair(userMessage, assistantMessage); // 🛡️ Day 19 核心补全

        return ...;
    }
```

---

## 3. 响应式流状态控制与元数据首包注入（CAS 机制）

对于基于 WebFlux 的流式 SSE 问答通道，我们需要将每个字符（Token）近乎零延迟地推送到前端。
* **痛点**：用户不仅想看到大模型吐出来的文字，还希望看到**本次回答到底命中了哪些知识库分段（参考文档）和哪些联网网页**。
* **无效的设计**：如果我们在 Flux 流的每一个分片（Chunk）里都带上完整的 RAG 召回列表和网页列表，会导致网络传输极度臃肿，产生巨大的宽带损耗与反序列化 CPU 性能瓶颈。
* **优雅的设计**：利用 **CAS（Compare-And-Set）原子操作**，在响应式流发出**第一个数据分片**时，将 RAG 召回分段与联网网页数据一次性缓存并组装随首包带回；后续的分片则只携带纯文本 Token，实现网络载荷的最优解。

### 3.1 状态控制源码实现解析

我们精读 [AiChatMessageServiceImpl.java#L330-L393](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/service/impl/AiChatMessageServiceImpl.java#L330-L393) 中的流映射操作：

```java
        StringBuffer contentBuffer = new StringBuffer();
        StringBuffer reasoningContentBuffer = new StringBuffer();

        // 1. 初始化原子标志与引用容器，控制流式包状态
        AtomicBoolean firstExecuteFlag = new AtomicBoolean(true); // 控制一次性注入
        AtomicReference<List<AiChatMessageRespVO.KnowledgeSegment>> cacheSegments = new AtomicReference<>();
        AtomicReference<List<AiWebSearchResponse.WebPage>> cacheWebSearchPages = new AtomicReference<>();

        return streamResponse.map(chunk -> {
            // 2. 🛡️ 首包拦截与元数据注入
            // 当 contentBuffer 为空（说明这是大模型吐出的第一个 Chunk 字符包）
            if (StrUtil.isEmpty(contentBuffer)) {
                // 利用 CAS 保证并发/流控制下，以下关联转换逻辑绝对仅执行一次
                if (firstExecuteFlag.compareAndSet(true, false)) {
                    // 查询文档主表，获取召回分段所属的文档名称
                    Map<Long, AiKnowledgeDocument> documentMap = knowledgeDocumentService.getKnowledgeDocumentMap(
                            convertSet(knowledgeSegments, AiKnowledgeSegmentSearchRespVO::getDocumentId));
                    
                    // 将 RAG 分段转换并缓存于原子引用中
                    cacheSegments.set(BeanUtils.toBean(knowledgeSegments, AiChatMessageRespVO.KnowledgeSegment.class, segment -> {
                        AiKnowledgeDocument document = documentMap.get(segment.getDocumentId());
                        segment.setDocumentName(document != null ? document.getName() : null);
                    }));
                    
                    // 将联网网页搜索数据缓存于原子引用中
                    if (webSearchResponse != null) {
                        cacheWebSearchPages.set(webSearchResponse.getLists());
                    }
                }
            }
            
            // 3. 提取当前 Chunk 分片中的增量文本和思维链推理步骤 (Reasoning Content)
            String newContent = AiUtils.getChatResponseContent(chunk);
            String newReasoningContent = AiUtils.getChatResponseReasoningContent(chunk);
            if (StrUtil.isNotEmpty(newContent)) {
                contentBuffer.append(newContent);
            }
            if (StrUtil.isNotEmpty(newReasoningContent)) {
                reasoningContentBuffer.append(newReasoningContent);
            }
            
            // 4. 返回响应对象：首包会附带装配好的 segments 与 webSearchPages，后续包这两个字段将自动为 null 
            return success(new AiChatMessageSendRespVO()
                    .setSend(BeanUtils.toBean(userMessage, AiChatMessageSendRespVO.Message.class))
                    .setReceive(BeanUtils.toBean(assistantMessage, AiChatMessageSendRespVO.Message.class)
                            .setContent(StrUtil.nullToDefault(newContent, ""))
                            .setReasoningContent(StrUtil.nullToDefault(newReasoningContent, ""))
                            .setSegments(cacheSegments.get())          // 注入首包
                            .setWebSearchPages(cacheWebSearchPages.get()) // 注入首包
                    ));
        })
```

---

## 4. 响应式流生命周期与容灾落盘机制

流式生成是一个长达数秒甚至数十秒的异步过程。在流传输的各个生命周期阶段，系统必须妥善处理数据一致性：

* **正常完成（`doOnComplete`）**：当整个 Flux 流顺利播完（LLM 回答结束），此时 `contentBuffer` 中存储了完整的文字。系统执行终态更新，将最终生成的回答和思维链落盘更新至 MySQL 对应消息记录中，并触发短期记忆追加与**长期向量记忆异步写入（Qdrant）**：
  ```java
  .doOnComplete(() -> {
      chatMessageMapper.updateById(new AiChatMessage().setId(assistantMessage.getId()).setContent(contentBuffer.toString()).setReasoningContent(reasoningContentBuffer.toString()));
      appendToShortTermHistory(conversation.getId(), userMessage, maxContexts);
      appendToShortTermHistory(conversation.getId(), assistantMessage, maxContexts);
      vectorMemoryService.asyncVectorizeChatPair(userMessage, assistantMessage);
  })
  ```
* **异常出错（`doOnError`）与中途取消（`doOnCancel`）**：如果大模型生成到一半由于网络错误断开，或者用户点击了“停止生成”按钮：
  * **若已生成了部分内容**（`contentBuffer` 不为空），则“保住残本”，将已生成的部分文本和推理步骤更新至 MySQL 中，保障历史可回溯。
  * **若尚未生成任何内容**（流一开始就崩了），则在 MySQL 中**物理擦除**之前插入的空回复记录（`deleteById`），防止产生无用的空数据垃圾。
  ```java
  .doOnError(throwable -> {
      if (StrUtil.isNotEmpty(contentBuffer)) {
          chatMessageMapper.updateById(new AiChatMessage().setId(assistantMessage.getId()).setContent(contentBuffer.toString()));
      } else {
          chatMessageMapper.deleteById(assistantMessage.getId());
      }
  })
  ```

---
