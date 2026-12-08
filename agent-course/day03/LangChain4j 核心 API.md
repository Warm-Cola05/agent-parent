# LangChain4j 核心 API 详解

在 Java AGI（通用人工智能）开发生态中，除了 Spring 官方的 Spring AI，**LangChain4j** 是另一个极其强大且备受欢迎的开源框架。它是 Python/JS 版 LangChain 在 Java 生态下的正统实现，不仅提供了底层大模型的极简集成，更首创了极其优雅的声明式高阶 API（`AiServices`），在企业级 Agent 落地中拥有极高的出镜率。

本节课的核心目标是：**掌握 LangChain4j 的底层核心抽象 API，学习声明式 AiServices 的使用，以及 Tool/Memory 的高级特性**。

---

## 1. LangChain4j 的核心 API 体系

LangChain4j 将底层大模型功能解耦为一系列低阶组件接口，以下是其最核心的 API：

### 1.1 聊天模型 (ChatLanguageModel)

- **核心接口**：

  ```java
  public interface ChatLanguageModel {
      Response<AiMessage> generate(List<ChatMessage> messages);
  }
  ```

  对于需要流式输出（Streaming）的场景，LangChain4j 提供了独立的流式模型接口 `StreamingChatLanguageModel`：

  ```java
  public interface StreamingChatLanguageModel {
      void generate(List<ChatMessage> messages, StreamingResponseHandler<AiMessage> handler);
  }
  ```

- **消息类型 (ChatMessage)**：

  - `SystemMessage`：系统角色设定。
  - `UserMessage`：用户提问。
  - `AiMessage`：大模型回复（可能包含生成的文本或工具调用指令）。
  - `ToolExecutionResultMessage`：工具执行结果的响应。

### 1.2 记忆系统 (ChatMemory)

LangChain4j 对聊天历史记录（Memory）的管理极为精细，提供了以下两个核心实现：

- `MessageWindowChatMemory`：基于消息条数的滑动窗口（如只保留最近 10 条消息）。
- `TokenWindowChatMemory`：基于 Token 数量的滑动窗口。它使用 `Tokenizer` 准确计算消息所消耗的 Token。当总 Token 超限时，会自动移除最早的消息，避免引发模型的上下文超限报错（非常适合对模型 Context 极其敏感的场景）。

---

## 2. 声明式高阶 API：AiServices

`AiServices` 是 LangChain4j 最具特色和杀伤力的设计。它借鉴了 Spring Data JPA 接口声明的思想：**你只需要定义一个 Java 接口，通过注解描述模型意图，LangChain4j 会在运行时自动生成该接口的代理实现**。

### 2.1 代码示例：声明式智能客服接口

```java
// 1. 定义一个 Java 接口
public interface CustomerAssistant {

    // 通过注解指定系统提示词，支持动态变量占位符
    @SystemMessage("你是一个专业的智能客服助手。目前正在服务的客户是：{{customerName}}")
    String chat(@UserMessage String userPrompt, @V("customerName") String name);

    // 还可以支持大模型输出结果直接反序列化为 Java POJO/Record 对象（强类型提取）
    @UserMessage("请从文本中提取人名和电话号码，文本内容是：{{text}}")
    ContactInfo extractContact(@V("text") String rawText);
}

// 对应的提取实体定义
record ContactInfo(String name, String phoneNumber) {}
```

### 2.2 AiServices 的装配与实例化

```java
// 2. 使用 AiServices 建造者模式进行配置与代理生成
ChatLanguageModel model = OpenAiChatModel.builder()
        .apiKey(System.getenv("OPENAI_API_KEY"))
        .build();

ChatMemory chatMemory = MessageWindowChatMemory.withMaxMessages(10);

CustomerAssistant assistant = AiServices.builder(CustomerAssistant.class)
        .chatLanguageModel(model)
        .chatMemory(chatMemory)
        .build();

// 3. 像调用普通本地服务一样进行多轮对话
String response = assistant.chat("我的订单什么时候发货？", "张三");
System.out.println(response);

// 提取结构化数据
ContactInfo info = assistant.extractContact("我叫李四，我的电话是18812345678");
System.out.println(info.name()); // 输出: 李四
```

---

## 3. 声明式工具箱与 Function Calling

在 LangChain4j 中，为 Agent 挂载外部工具极其简单：**你只需要写一个普通的 Java 类，在方法上打上** `@Tool` **注解即可**。

### 3.1 定义工具类

```java
public class WeatherService {

    @Tool("查询指定城市的实时天气情况")
    public String getWeather(String city) {
        // 本地执行实际的网络 API 请求
        return city + "今天晴，气温 25℃";
    }
}
```

### 3.2 将工具绑定至 AiServices

在实例化时，直接将工具类对象传入 `tools()` 方法中。`AiServices` 会在底层利用反射解析方法上的注解和参数描述，组装成 Tool Specification 发送给大模型；在大模型返回工具调用响应时，会自动调用该方法，并将返回值回传给大模型：

```java
CustomerAssistant assistant = AiServices.builder(CustomerAssistant.class)
        .chatLanguageModel(model)
        .tools(new WeatherService()) // 绑定工具
        .chatMemory(chatMemory)
        .build();

// 此时问大模型：“上海今天天气怎么样？”，大模型会自主调用 getWeather("上海")
String result = assistant.chat("上海今天天气怎么样？", "用户A");
```

---

## 课后思考与作业

1. LangChain4j 的 `TokenWindowChatMemory` 与 `MessageWindowChatMemory` 相比，有哪些应用优势？为什么在大模型开发中通常推荐使用基于 Token 裁剪的记忆系统？
2. 在 `AiServices` 自动反序列化提取 JSON 实体（如 `ContactInfo`）时，如果在提示词中没有严格限制，且模型返回了非规范的文本，底层反序列化会发生什么？我们可以使用什么手段降低提取失败的概率？