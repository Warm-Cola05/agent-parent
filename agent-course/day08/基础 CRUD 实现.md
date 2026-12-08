# 基础 CRUD 实现

在基于多大模型驱动的 Agent 智能体系统中，如何规范地在后台对各大 AI 厂商（如阿里云百炼 DashScope、DeepSeek、智谱 AI）的 API 密钥、模型型号、温度系数（Temperature）及 Token 上限进行统一持久化管理，是实现 SaaS 多租户热切换与在线纳管的基础。

本节课我们将围绕 AI 模型的 **DO 实体设计、传输对象（VO）约束、Service 业务校验逻辑以及 WebFlux 控制器接口封装**，全面讲解大模型元数据 CRUD 管理的研发思路。

---

## 1. 领域模型设计思路 (Domain & Entity Design)

在 `ai_model` 数据表与对应的 Java 实体 [AiModel.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/domain/AiModel.java) 中，我们将模型元数据划分为三类核心属性：

### 1.1 身份标识与平台枚举 (Identification & Platform)
* **`id`**：模型主键自增 ID，供上层 Agent 角色（`ai_chat_role`）或会话（`ai_chat_conversation`）进行关联引用。
* **`platform`**：对应厂商平台标识枚举 `AiPlatformEnum`（如 `DASHSCOPE` / `DEEP_SEEK` / `ZHI_PU`）。决定了底层选用哪套 API 通信驱动。
* **`type`**：对应模型能力类型枚举 `AiModelTypeEnum`（如 `CHAT` 对话、`EMBEDDING` 向量嵌入、`RERANK` 检索重排）。上层业务会基于 `type` 进行过滤筛选。
* **`model`**：物理厂商模型标识，如 `qwen-max`、`qwen-plus`、`deepseek-chat`。
* **`apikey`**：平台分配的密钥字符串。

### 1.2 超参数与运行控制配置 (Hyperparameters)
* **`temperature` (温度系数)**：浮点数（一般在 0.0 ~ 2.0 之间）。较低值输出确定性高、较收敛，较高值增加回复的多样性与创意度。
* **`maxTokens` (单条输出 Token 上限)**：控制单次大模型回复的最大生成长度。
* **`maxContexts` (上下文关联消息上限)**：定义历史对话记忆携带的最大条数，防止上下文膨胀导致超出上下文窗口上限。

### 1.3 状态与生命周期控制 (Status & Auditing)
* **`status`**：模型启用/禁用状态（`CommonStatusEnum`）。当某个模型 API 欠费或废弃时，设为禁用状态可在调用入口处精准封堵。
* **`BaseEntity` 继承扩展**：继承基类的 `creator`、`createTime`、`updater`、`updateTime` 及 `deleted` 逻辑删除标记，实现规范审计。

---

## 2. 传输层与入参校验设计思路 (VO & Validation)

在 `controller/admin/vo` 包下，设计了 `AiModelSaveReqVO` 与 `AiModelPageReqVO` 传输对象，其主要思路如下：

1. **解耦实体与请求参数**：不直接暴露 DO 实体，新增/修改复用 `AiModelSaveReqVO`，查询使用 `AiModelPageReqVO`。
2. **JSR-303 强校验注解**：在提交修改时对 `name`、`platform`、`model` 等关键必填项添加 `@NotEmpty` / `@NotNull` 校验，温度值范围通过 `@Min` / `@Max` 防御越界脏数据。

---

## 3. 业务服务层校验与操作思路 (Service Business Logic)

在 `AiModelServiceImpl` 中，模型 CRUD 并不只是简单的数据库读写，它承载着两道关键的业务防护屏障：

### 3.1 新增与修改的双重合法性校验
* **平台合规校验**：在保存前触发 `AiPlatformEnum.validatePlatform(...)`，确保前端传入的平台标识属于系统预定义枚举范围，防止非法的字符串写入数据库导致后续无法解析。
* **记录存在性校验**：在 `updateModel` 与 `deleteModel` 前，通过 `validateModelExists(id)` 提前拦截无效操作。如果记录不存在，抛出 `MODEL_NOT_EXISTS` 标准业务异常。

### 3.2 模型状态拦截与热更新挂载
* **调用前状态关卡 (`validateModel`)**：业务模块获取 `ChatModel` 或 `EmbeddingModel` 之前，必须调用 `validateModel(id)` 确认该模型状态为“启用”。若被管理员禁用了，直接中断调用抛出 `MODEL_DISABLE`，防止无谓的网络 IO 开销。
* **热更新解耦钩子 (`evictModelCache`)**：当管理员调用 `updateModel` 修改了 API Key 或删除配置时，触发底层的缓存清空方法，使后续请求能立刻感知新配置。

---

## 4. 控制器层响应式封装思路 (Controller REST API)

在响应式 WebFlux 控制器 `AdminModelController` 中，暴露了符合 RESTful 规范的接口：

1. **全量 Mono 异步响应包裹**：所有 Endpoint（`/create`、`/update`、`/delete`、`/get`、`/page`）均返回 `Mono<CommonResult<T>>` 格式，充分契合 Netty EventLoop 无阻塞架构。
2. **动态元数据列表接口 (`/metadata`)**：向前端管理界面提供系统当前支持的所有 `AiPlatformEnum` (平台列表) 与 `AiModelTypeEnum` (模型类型列表) 下拉框元数据，实现前后端元数据的无缝联动。
