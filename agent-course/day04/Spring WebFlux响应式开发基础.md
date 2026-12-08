# Spring WebFlux响应式开发基础

在现代大模型应用与智能体（Agent）开发中，流式响应（Streaming Output）、多路复用以及高并发的工具/数据库调用是核心诉求。本节课将从响应式开发的基本知识出发，深入剖析本项目（基于 Spring WebFlux、Spring AI、Redis 与 Qdrant）的整体架构，并详细讲解 RAG、Memory（记忆系统）与 Tool（工具调用）是如何作为核心拼图无缝整合进响应式架构中的。

---

## 1. 响应式开发基本知识

在传统的 **Spring MVC** 中，采用的是 **Servlet 阻塞 I/O 模型**（Thread-per-Request）：每个用户请求都会分配一个独立的线程，该线程从请求进入、读取数据库、调用外部大模型 API、直至响应返回的整个过程中一直处于阻塞挂起状态。

而在 **Spring WebFlux** 中，采用的是 **响应式非阻塞模型**（基于 Reactor 库和 Netty 异步服务器）：

- **事件循环（Event Loop）**：使用极少数的固定线程（通常为 CPU 核心数）来轮询处理大量的并发连接。当遇到 I/O 操作（如发起 HTTP 请求调用大模型、或者查询向量数据库）时，当前线程不会挂起等待，而是注册一个回调并立即去处理其他请求。当 I/O 结果返回时，事件循环会重新调度线程来处理后续逻辑。
- **核心反应式类型**：
  - `Mono<T>`：表示 0 个或 1 个异步结果的容器（例如：查询单个会话配置、删除一个对话）。
  - `Flux<T>`：表示 0 个或多个异步数据流的容器（例如：流式输出大模型的 Token 序列、SSE 事件流）。

#### 1.3 响应式流规范与核心组件 (Reactive Streams Specification)

响应式编程并非空中楼阁，其底层建立在 Java 官方的**响应式流规范 (Reactive Streams)之上。该规范为了解决在高并发、非阻塞数据传输中的“背压 (Backpressure)”控制，定义了四个关键接口**构成的基础架构：

##### 1. `Publisher<T>` (发布者/生产者)

- **角色**：负责生成或发射数据流。
- **核心方法**：`void subscribe(Subscriber<? super T> s)`。
- **特点**：在被订阅（Subscription）之前，发布者不会真正开始生成或推送任何数据（惰性冷流模式）。

##### 2. `Subscriber<T>` (订阅者/消费者)

- **角色**：负责接收并消费发布者产生的数据。
- **核心方法**：
  - `void onSubscribe(Subscription s)`：订阅成功时的回调，接收一个 Subscription 桥梁对象。
  - `void onNext(T t)`：每接收到一个新数据元素时的回调（如大模型流式输出中的每一个分片 Token）。
  - `void onError(Throwable t)`：流式传输发生异常（如 LLM 超时或连接中断）时的终止信号回调。
  - `void onComplete()`：流式传输正常结束（LLM 吐字完成）时的终止信号回调。

##### 3. `Subscription` (订阅桥梁/背压控制键)

- **角色**：发布者与订阅者之间的“契约纽带”，也是实现\*\*背压 (Backpressure)\*\*的核心要素。
- **核心方法**：
  - `void request(long n)`：订阅者根据自身的处理能力，主动向发布者请求 $n$ 个数据元素。发布者严格禁止发送超过该请求数量的数据，防止慢消费者被快生产者撑爆内存。
  - `void cancel()`：订阅者主动断开流式传输，释放连接资源（例如：用户在前端主动点击了“停止生成”按钮时触发客户端取消请求）。

##### 4. `Processor<T, R>` (处理器/中间算子)

- **角色**：它既是一个 `Subscriber`，又是一个 `Publisher`。
- **特点**：用于在数据流动过程中，对流分片做中间映射、过滤、包装或转换（如将 `Flux<ChatResponse>` 转换为包含思维链内容的 `Flux<CommonResult<AiChatMessageSendRespVO>>`）。

##### 核心组件交互时序图 (Mermaid)：

```mermaid
sequenceDiagram
    autonumber
    Subscriber->>Publisher: 1. subscribe(Subscriber) 建立订阅
    Publisher->>Subscriber: 2. onSubscribe(Subscription) 确认订阅并传递控制键
    Subscriber->>Publisher: 3. request(n) 向上游申请 n 个元素 (背压控制)
    loop 循环传输
        Publisher->>Subscriber: 4. onNext(data) 推送单条数据分片
    end
    alt 正常结束
        Publisher->>Subscriber: 5. onComplete() 发送完成信号，链路关闭
    else 发生异常
        Publisher->>Subscriber: 5. onError(error) 发送终止异常，释放资源
    end
```

> \[!TIP\] **为什么 Agent 开发首选 WebFlux？**
>
> 1. **大模型流式响应（SSE）**：LLM 生成文本是逐个 Token 输出的。通过 WebFlux 的 `Flux<String>` 可以将 Token 实时推送给前端，极大地减少首字延迟（LCP）。
> 2. **异步高并发调用**：智能体（Agent）常常需要同时并行调用多个 Tool，或者向向量数据库（Qdrant）检索背景知识。非阻塞 I/O 能在不增加线程开销的情况下，完美支撑极高的吞吐量。

---

## 2. 项目整体架构与模块结构图

在目前的开发与运行部署中，本项目采用的是更加紧凑、高效的**单体架构（Monolithic Architecture）**。前端（agent-web）与核心后端服务（agent-admin）直接建立通信，无需经过微服务网关（Gateway）与 Feign 远程调用，这不仅简化了开发和部署流程，同时也消除了网络代理的潜在延迟。

### 2.1 单体拓扑结构图

```mermaid
graph TD
    A["agent-web (前端 UI - Vue3/Vite/TS)"] <-->|HTTP / SSE 响应式数据流| B["agent-admin (核心后端 - Spring Boot & WebFlux)"]
    
    subgraph 后端核心组件 [agent-admin 后端核心组件]
        B1["AppMessageController (WebFlux 控制器)"]
        B2["AiChatMessageServiceImpl (核心逻辑业务层)"]
        B3["BaseTool / HistoryMemoryTool (智能工具箱)"]
        
        B1 --> B2
        B2 --> B3
    end
    
    subgraph 外部依赖层 [外部依赖层]
        C1[("MySQL (长期归档/角色配置)")]
        C2[("Redis (短期记忆/会话缓存)")]
        C3[("Qdrant (RAG 向量数据库)")]
        C4["DashScope / 大模型 API"]
        
        B2 -->|MyBatis-Plus| C1
        B2 -->|StringRedisTemplate| C2
        B2 -->|VectorStore / gRPC| C3
        B2 -->|Spring AI Client| C4
    end
```

- **\[agent-web\](file:///Users/mj/ideaProjects/agent-parent/agent-web)**：前端客户端，直接通过反向代理或直连方式向后端发送 HTTP 请求，并使用 EventSource（SSE）实时接收和流式渲染大模型的 Token 和思维链。
- **\[agent-admin\](file:///Users/mj/ideaProjects/agent-parent/agent-admin)**：单体后端的唯一服务，采用响应式 Spring WebFlux 框架。它既负责处理 RESTful 业务接口与 Filter 鉴权，也承载着与大模型（DashScope）、向量库（Qdrant）、关系库（MySQL）及高速缓存（Redis）交互的核心服务逻辑。

---

## 3. 核心设计：RAG、Memory 与 Tool 的响应式整合

在 `agent-admin` 服务的 \[AiChatMessageServiceImpl.java\](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/service/impl/AiChatMessageServiceImpl.java) 中，一个完整的用户提问生命周期并非单一的线性流程，而是将 **RAG（检索增强生成）**、**Memory（双通道记忆系统）** 与 **Tool（工具链）** 三者以响应式流的形式紧密连接在一起。

### 3.1 核心三大支柱的整合逻辑

```
  +--------------------------------------------------------------+
  |              RAG (Retrieval-Augmented Generation)            |
  |  在用户提问进入时，异步读取 Qdrant 向量数据库，召回 Top-N 的  |
  |  法律或特定领域知识片段，并将它们格式化组装进用户消息的 Header  |
  +--------------------------------------------------------------+
                                 |
                                 v
  +--------------------------------------------------------------+
  |                  Memory (双通道混合记忆系统)                  |
  |  - 短期通道：基于 Redis Caching（1小时 TTL）读取和截取最近的   |
  |    活跃对话窗口，跳过繁重的 MySQL 全表查询，降低系统延迟；       |
  |  - 长期通道：大模型可通过内置 Tool 触发回溯检索 MySQL 长期存档。 |
  +--------------------------------------------------------------+
                                 |
                                 v
  +--------------------------------------------------------------+
  |                    Tool (动态组件/工具执行链)                 |
  |  注册在 Spring AI 的 Tool 拦截链中，允许大模型在多轮对话中    |
  |  自主规划并触发外部业务工具，实时注入外部计算与事实能力。       |
  +--------------------------------------------------------------+
```

---

## 4. 响应式 Agent 请求生命周期时序图

以下是用户发送一条消息并获取流式回答时，系统在响应式工作线程（`reactor-http-nio` 与 `boundedElastic` 线程池）之间的交互时序图。

该图生动地展示了单体架构下，Redis 短期活跃缓存（Memory）、Qdrant 知识找回（RAG）、MySQL 长期归档与大模型流式调用是如何无缝流转的：

```mermaid
sequenceDiagram
    autonumber
    actor User as 用户 (Browser)
    participant CTRL as AppMessageController
    participant SVC as AiChatMessageServiceImpl
    participant Redis as Redis (短期缓存)
    participant Qdrant as Qdrant (RAG检索)
    participant LLM as LLM (DashScope API)
    participant MySQL as MySQL (长期存档)

    User->>CTRL: 1. 发送提问流请求 (POST /stream)
    Note over CTRL, SVC: 转移至 boundedElastic 线程池运行阻塞 I/O
    CTRL->>SVC: 2. 触发流式聊天方法
    
    SVC->>Redis: 3. 【Memory】尝试获取短期会话缓存 (opsForValue.get)
    alt 缓存命中 (Cache Hit)
        Redis-->>SVC: 返回活跃的最近 N 条历史对话
    else 缓存未命中 (Cache Miss)
        SVC->>MySQL: 从数据库加载该会话的最近历史
        MySQL-->>SVC: 返回数据记录
        SVC->>Redis: 同步写入 Redis 缓存 (设置1小时过期)
    end
    
    SVC->>Qdrant: 4. 【RAG】向量搜索与相关性评分召回相关知识分段
    Qdrant-->>SVC: 返回相关的知识片段数据
    
    SVC->>MySQL: 5. 将本次 User 提问消息写入 MySQL 归档
    MySQL-->>SVC: 返回生成的消息 ID
    SVC->>MySQL: 6. 在 MySQL 中为 Assistant 创建一条初始的空消息记录
    
    SVC->>SVC: 7. 拼装 Prompt (System + History + Context Documents + User Question)
    SVC->>LLM: 8. 激活工具回调链，调用流式大模型 (chatModel.stream)
    LLM-->>SVC: 9. 建立流连接，返回 Flux<ChatResponse> 反应式流
    SVC-->>CTRL: 10. 返回转换为响应 VO 的 Flux 流
    CTRL-->>User: 11. 【SSE推送】向浏览器源源不断推送响应分片 (Token & Reasoning)

    Note over User, LLM: 浏览器端实时渲染 Markdown 文本及思维链动画

    opt 大模型需要使用外部工具 / 历史回溯
        LLM->>SVC: 触发 query_historical_conversations / 其它 Tool
        SVC->>MySQL: 【长期记忆】执行模糊检索 MySQL 历史存档并返回
        SVC-->>LLM: 反馈 Tool 执行的文本结果
    end

    Note over SVC: 当 Flux 流完成 (doOnComplete)
    SVC->>MySQL: 12. 异步更新 Assistant 最终生成的回答内容至 MySQL
    SVC->>Redis: 13. 【Memory】将 User 提问与 Assistant 答案追加到 Redis 并修剪长度
    SVC-->>User: 14. 关闭 SSE 流连接，本次对话请求结束
```

---

## 5. 核心代码设计范式

在响应式架构中，处理流式数据的核心在于不要阻断底层的 Reactor 线程。我们需要合理地通过线程调度器将阻塞操作（如 MySQL 读写、Qdrant 搜索）派发至 `Schedulers.boundedElastic()`，保证网关与控制器 Netty 线程的绝对空闲。

### 5.1 控制器响应式接口声明

在控制器 \[AppMessageController.java\](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/controller/admin/AppMessageController.java) 中，我们返回 `Flux` 流，并对其使用 `subscribeOn` 进行线程隔离保护：

```java
@PostMapping(value = "/send-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public Flux<CommonResult<AiChatMessageSendRespVO>> sendChatMessageStream(
        @Valid @RequestBody AiChatMessageSendReqVO sendReqVO) {
    Long userId = SecurityContextHolder.getUserId();
    // 线程隔离：将阻塞业务（MySQL写入、Qdrant检索、LLM阻塞同步调用）切换至 boundedElastic 线程池执行
    return chatMessageService.sendChatMessageStream(sendReqVO, userId)
            .subscribeOn(Schedulers.boundedElastic());
}
```

#### 深度解析：为什么必须使用 `subscribeOn(Schedulers.boundedElastic())`？

在 Spring WebFlux 中，底层的 HTTP 请求默认由 **Netty Event Loop 线程**（通常命名为 `reactor-http-nio-*`）负责接收并运行。Netty 线程的数量极其宝贵（默认等于 CPU 物理核心数）。

- **阻塞的危害**：如果我们在服务层执行了任何阻塞操作（例如：MyBatis 的 JDBC 阻塞查询、Qdrant 向量库的同步 gRPC 查询、文件读写、或者 HTTP 同步调用大模型），这些 Netty 线程就会被死死卡住。一旦所有 Netty 线程都被卡住，整个 Web 服务器将**无法响应任何新的网络请求**，即使 CPU 空闲，吞吐量也会瞬间降为 0！
- **解决之道**：`subscribeOn(Schedulers.boundedElastic())` 的核心作用是**将整个响应式流的“订阅（Subscription）”动作及其上游的所有数据产生逻辑，重定向到专用的弹性阻塞线程池（**`boundedElastic`**）中执行**。这意味着 MySQL 读写、向量匹配等耗时阻断操作都会安全地在后台弹性线程中运行，而 Netty 线程在发起订阅后会立刻返回，继续处理下一轮的网络请求。

---

#### 衍生扩展：Reactor 核心线程调度 API

Reactor 提供了 `Schedulers` 类，封装了多种不同场景下的线程模型。以下是面试与企业级开发中最核心的 4 大调度器：

##### 1. `Schedulers.boundedElastic()`（有界弹性线程池）

- **应用场景**：JDBC 数据库查询（MyBatis-Plus）、外部同步 HTTP 请求、本地磁盘文件读写（I/O 密集型操作）。
- **设计细节**：它会根据需要创建新的线程，并且最大线程数是有界的（默认是 CPU 核心数 $\times 10$）。当线程闲置时会被回收（默认 60 秒 TTL）。如果达到最大线程限制，任务会进入队列排队，避免因线程创建过多导致 OOM。

##### 2. `Schedulers.parallel()`（并行线程池）

- **应用场景**：纯 CPU 密集型计算（例如：大量的加密解密、文本分词算子、RAG 向量相似度本地余弦计算、JSON 深度解析）。
- **设计细节**：线程池大小固定，默认等于 CPU 物理核心数。它严禁运行任何可能引发线程挂起阻塞的代码，只适合做快速、高效的数学运算。

##### 3. `Schedulers.single()`（单线程调度器）

- **应用场景**：需要保证执行顺序、或者共享状态不需要加锁的串行背景任务（例如：串行生成对话会话编号、周期性单线程心跳检测）。
- **设计细节**：所有任务由同一个固定的后台线程顺序执行。

##### 4. `Schedulers.immediate()`（即时调度器）

- **应用场景**：不需要进行线程上下文切换的快速本地操作。
- **设计细节**：直接在当前的调用线程上同步运行，不引入任何新的线程和开销。

---

#### 核心对比：`subscribeOn` 与 `publishOn`

很多初学者容易混淆 `subscribeOn` 与 `publishOn`，它们改变线程的时机和作用范围完全不同：

| 调度 API | 影响范围 | 切换方向 | 常用场景 |
| --- | --- | --- | --- |
| `subscribeOn(Scheduler)` | 影响**整个流的源头**（即从订阅点向上溯源的所有操作） | **向上逆流影响**，不管写在流的什么位置都生效（但通常习惯写在流的末尾） | 将传统 JDBC 或第三方阻塞 client 的整个数据源生成逻辑转移至阻塞线程池中 |
| `publishOn(Scheduler)` | 影响**其后紧跟的所有下游操作**，直至遇到下一个 `publishOn` | **向下顺流影响**，只对其行后的算子生效 | 在流的中间某个环节需要耗时计算时临时切换线程（如先用 `Schedulers.boundedElastic()` 捞取数据，再用 `publishOn(Schedulers.parallel())` 做 CPU 密集的文本分词） |

##### 线程流转直观对照图：

```
Source.create(...)             <-- 1. [subscribeOn 生效] 此处的源数据生产在 boundedElastic 线程中运行
      .map(data -> ...) 
      .publishOn(parallel())   <-- 2. [publishOn 切换] 切换线程为 parallel
      .filter(data -> ...)     <-- 3. 此处的过滤和下游消费在 parallel 线程中运行
      .subscribe();
```

---

### 5.2 长期记忆回溯工具（Tool）与 ToolContext 设计

我们在 \[HistoryMemoryTool.java\]中开发的历史回溯工具，巧妙地利用了 Spring AI 的 `ToolContext` 传输会话 ID，避免了由模型胡乱捏造参数所导致的数据越权漏洞：

```java
@Component
public class HistoryMemoryTool implements BaseTool {

    @Resource
    private AiChatMessageMapper chatMessageMapper;

    @Tool(name = "query_historical_conversations",
          description = "查询当前会话在数据库中的较早历史聊天记录。当用户问及很久以前讨论过的内容、或者上下文对话中不存在的历史事实时调用。")
    public String queryHistory(String query, ToolContext toolContext) {
        // 从 Spring AI 工具上下文中安全获取经过后端强绑定的 conversationId
        Long conversationId = (Long) toolContext.getContext().get(AiUtils.TOOL_CONTEXT_CONVERSATION_ID);
        if (conversationId == null) {
            return "【错误】无法定位会话，查询失败。";
        }
        
        // 执行 MySQL 查询...
        LambdaQueryWrapper<AiChatMessage> queryWrapper = new LambdaQueryWrapper<AiChatMessage>()
                .eq(AiChatMessage::getConversationId, conversationId)
                .like(StrUtil.isNotBlank(query), AiChatMessage::getContent, query)
                .orderByDesc(AiChatMessage::getId)
                .last("LIMIT 20");
                
        List<AiChatMessage> messages = chatMessageMapper.selectList(queryWrapper);
        // 格式化输出为对话文本返回给模型...
        return formatMessages(messages);
    }
}
```
