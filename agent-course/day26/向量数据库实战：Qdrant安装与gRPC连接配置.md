# 向量数据库实战：Qdrant 安装与 gRPC 连接配置

在检索增强生成（RAG）系统中，向量数据库（Vector Database）专门用于高效存储、索引与检索高维向量及其元数据（Payload）。其中，**Qdrant** 是目前业界主流、性能极高且由 Rust 语言编写的高性能开源向量数据库。

本节课我们将深入 Qdrant 数据库的物理部署与客户端集成细节，重点解析 Qdrant 双端口（6333 与 6334）的核心差异，结合配置文件及模型工厂中的 [AiModelFactoryImpl.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/AiModelFactoryImpl.java#L121-L137) 源码，剖析 Spring AI 底层通过高吞吐 gRPC 协议与远程 Qdrant 建立网络连接与 Schema 初始化的完整过程。

---

## 1. Qdrant 向量数据库简介与核心概念

在 Qdrant 中，数据存储与组织遵循以下核心对象层次：

* **Collection (集合)**：等同于关系型数据库中的“表”。每个 Collection 里的所有向量必须拥有相同的维度数（Dimension）和度量标准（如 Cosine 或 Dot Product）。
* **Point (数据点)**：等同于表中的“行”。每个 Point 包含：
  1. `id`：唯一主键（支持 UUID 或无符号整数）。
  2. `vector`：高维稠密浮点数数组（如 `[0.12, -0.4, ...]`）。
  3. `payload`：KV 键值对形式的元数据 JSON 对象（如 `{"knowledgeId": 1, "content": "..."}`）。 Qdrant 支持对 Payload 字段创建过滤索引（Filtering Index），以实现检索时的硬性条件预过滤。

---

## 2. Qdrant 安装部署与端口防坑指南

### 2.1 基于 Docker 部署 Qdrant

在生产或开发环境，最便捷的部署方式是运行官方 Docker 镜像：

```bash
docker run -d --name qdrant \
  -p 6333:6333 \
  -p 6334:6334 \
  -v $(pwd)/qdrant_storage:/qdrant/storage \
  qdrant/qdrant
```

### 2.2 核心端口：6333 (HTTP) vs. 6334 (gRPC)

Qdrant 暴露了两个极其重要的网络端口，很多初学者在连接配置时经常在此踩坑：

| 端口号 | 传输协议 | 主要用途 | 性能与开发特征 |
| :--- | :--- | :--- | :--- |
| **`6333`** | **HTTP / REST** | Web Dashboard 控制台（Qdrant Web UI）、curl HTTP API 请求、索引创建与运维监控。 | 开发调试极其友好，可以通过浏览器直接访问进行可视化操作，但网络封包大、高并发吞吐较低。 |
| **`6334`** | **gRPC / Protocol Buffers** | 各语言 SDK（Java, Python, Go）的批量数据写入、相似度向量检索、Payload 复杂条件过滤。 | **高性能生产标准**。基于 HTTP/2 协议，使用 protobuf 二进制序列化，连接多路复用，传输延迟极低，吞吐量比 HTTP 高出数倍。 |

> [!CAUTION]
> **开发配置避坑：**
> 在 Spring Boot + Spring AI 框架中，`QdrantVectorStore` 客户端底层**强制使用 gRPC 协议**进行向量数据交换与检索。因此，在 Java 配置连接时，端口参数必须指向 gRPC 端口 **`6334`**，如果错误地配置为 HTTP 端口 `6333`，系统将直接报 Grpc 通信超时或拒绝连接错误。

---

## 3. Spring Boot 工程配置与动态实例化

### 3.1 配置文件解密

在我们的 [application-dev.yaml](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/resources/application-dev.yaml#L2-L11) 开发配置文件中，我们完成了 Qdrant 的基础连接定义：

```yaml
spring:
  ai:
    vectorstore:
      qdrant:
        initialize-schema: true        # 🛡️ 启用：当 Collection 不存在时，客户端连接后自动创建表 Schema
        collection-name: knowledge_segment # 默认 Collection 名称
        host: localhost           # 远程向量数据库 IP
        port: 6334                     # 指向 gRPC 高性能端口！
        api-key: 'your-password'          # 通信鉴权 Token
```

### 3.2 为什么排除 Qdrant 的 Spring Boot 自动装配？

细心的同学在 [application-dev.yaml#L21-L24](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/resources/application-dev.yaml#L21-L24) 中会注意到以下配置：

```yaml
  autoconfigure:
    exclude:
      - org.springframework.ai.vectorstore.qdrant.autoconfigure.QdrantVectorStoreAutoConfiguration
```

> [!IMPORTANT]
> **多向量库动态装配设计模式（Multi-Model Vector Store）**
> 
> 如果我们不排除 Spring Boot 的默认自动装配，Spring 容器启动时会自动读取 yaml 属性，强制创建唯一的单例全局 `VectorStore` Bean。
> 然而在实际的 Agent 平台中，**不同的知识库绑定的 Embedding 向量化模型各不相同**（如知识库 A 绑定 1024 维的通义千问，知识库 B 绑定 1536 维的 OpenAI ），如果强制用一个单例 Qdrant 客户端，是无法支持多种维度向量并存写入的。
> 因此我们主动排除它，改为由我们编写的 [AiModelFactoryImpl.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/AiModelFactoryImpl.java) 根据知识库对应的 `EmbeddingModel` 运行时**动态、按需、多例**创建。

---

### 3.3 模型工厂中 gRPC 客户端的动态创建

我们来看看 [AiModelFactoryImpl.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/core/AiModelFactoryImpl.java#L121-L137) 中，如何手工基于 `QdrantGrpcClient` 拼装 gRPC 连接：

```java
    @SneakyThrows
    private VectorStore buildQdrantVectorStore(EmbeddingModel embeddingModel) {
        // 1. 实例化 Spring AI 原生的自动配置辅助器和配置属性类
        QdrantVectorStoreAutoConfiguration configuration = new QdrantVectorStoreAutoConfiguration();
        QdrantVectorStoreProperties properties = SpringUtil.getBean(QdrantVectorStoreProperties.class);
        
        // 2. 🛡️ 构建 gRPC 通信客户端底层连接参数
        QdrantGrpcClient.Builder grpcClientBuilder = QdrantGrpcClient.newBuilder(
                properties.getHost(), 
                properties.getPort(), // 传入 6334 端口
                properties.isUseTls() // 是否启用安全加密传输
        );
        
        // 如果 Qdrant 开启了访问鉴权，载入 ApiKey
        if (StrUtil.isNotEmpty(properties.getApiKey())) {
            grpcClientBuilder.withApiKey(properties.getApiKey());
        }
        
        // 3. 构建高并发复用的 QdrantClient 实例
        QdrantClient qdrantClient = new QdrantClient(grpcClientBuilder.build());
        
        // 4. 将动态产生的 EmbeddingModel、连接属性和 gRPC 客户端绑定，装配成 VectorStore
        QdrantVectorStore vectorStore = configuration.vectorStore(embeddingModel, properties, qdrantClient,
                getObservationRegistry(), getCustomObservationConvention(), getBatchingStrategy());
        
        // 5. 🛡️ 执行生命周期回调：该步骤会通过 gRPC 向 Qdrant 发起 Collection Schema 检测。
        // 如果 initialize-schema=true 且 Qdrant 中该表不存在，客户端将根据当前 EmbeddingModel 的维度
        // 以及 Cosine 距离算法，在 Qdrant 物理端建好 Collection 集合表。
        vectorStore.afterPropertiesSet();
        return vectorStore;
    }
```

---

## 4. 课堂练习

### 4.1 思考题
为什么在大并发高吞吐场景下，gRPC 协议的传输性能远远优于传统的 HTTP REST API 协议？试从协议帧格式、连接复用以及内容序列化三个维度进行对比说明。

---

### 4.2 实践设计题
如果我们需要在项目里搭建双机高可用的 Qdrant 集群，并且希望开发环境和生产环境共用一套 Qdrant 物理服务，但数据完全物理隔离。
1. 请给出在 Qdrant 中实现数据多租户/多环境隔离的两种主流设计方案；
2. 给出其中在 Spring Boot yaml 文件中通过动态 Profile 进行 `collection-name` 区分配置的具体 YAML 代码片段。
