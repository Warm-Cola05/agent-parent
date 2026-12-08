# Spring AI Alibaba 核心 API 详解

**Spring AI Alibaba** 是阿里巴巴官方推出、基于 Spring AI 统一抽象层进行了深度定制的子项目。它针对阿里云百炼平台（DashScope）底层的 **通义千问（Qwen）** 大模型系列、**通义万相（Image）** 图像生成模型以及语音服务（TTS/ASR）等，提供了开箱即用的微服务组件集成。

本节课的核心目标是：**掌握 Spring AI Alibaba 的核心 API 接口与配置项，学会开启大模型的“内置联网搜索”与“思维链推理”能力，掌握万相图像生成 API 的使用**。

---

## 1. 核心模型接口与配置

Spring AI Alibaba 实现了 Spring AI 的标准规范，并将其绑定至阿里百炼平台的具体服务：

### 1.1 聊天模型 (DashScopeChatModel)

- **API 与组件结构**： 在底层，它通过包装 `DashScopeApi` 与百炼进行通信，支持非流式 `call` 与流式 `stream`。
- **模型专有配置参数 (DashScopeChatOptions)**： 除了通用的 `temperature`、`topP` 之外，`DashScopeChatOptions` 提供了很多阿里专属的高阶控制参数：
  - `.enableThinking(Boolean)`：是否开启 **DeepSeek-R1 / Qwen-Max** 等推理模型的思维链流输出。
  - `.enableSearch(Boolean)`：是否开启**阿里云内置联网搜索插件**。
  - `.incrementalOutput(Boolean)`：增量输出模式（流式输出时只返回最新产生的 Token，大大降低网络开销）。

---

## 2. 代码示例：大模型对话与思维链控制

以下是使用 `DashScopeChatModel` 动态控制推理流与普通流的代码案例：

```java
@RestController
@RequestMapping("/ai/qwen")
public class QwenChatController {

    private final ChatModel chatModel;

    public QwenChatController(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    // 流式对话，并根据参数开启/关闭推理模式（Deep Thinking）
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> streamChat(@RequestParam String prompt, @RequestParam boolean useReasoning) {
        
        // 动态构建通义专有的配置选项
        DashScopeChatOptions options = DashScopeChatOptions.builder()
                .model("qwen-max") // 指定使用百炼旗舰大模型
                .temperature(0.7)
                .enableThinking(useReasoning) // 开启/关闭深度思考
                .build();

        Prompt promptObject = new Prompt(prompt, options);

        return chatModel.stream(promptObject)
                .map(response -> {
                    // 获取生成的消息内容
                    Generation gen = response.getResult();
                    // 在 Spring AI Alibaba 中，推理思维链内容可以通过 gen.getMetadata() 或专有字段获取
                    return gen.getOutput().getContent();
                });
    }
}
```

---

## 3. 高阶功能：大模型内置联网搜索 (Web Search)

大模型的预训练数据具有时效性。为了让 Agent 回答最新的实时资讯，通义千问提供了**官方内置的联网搜索插件**。我们不需要自己对接搜索引擎 API，只需在 Options 中一键开启：

### 3.1 开启联网搜索代码示例

```java
@GetMapping("/search-chat")
public String searchChat(@RequestParam String prompt) {
    
    // 一键开启阿里官方内置搜索引擎插件
    DashScopeChatOptions options = DashScopeChatOptions.builder()
            .model("qwen-plus")
            .enableSearch(true) // 开启联网搜索！
            .build();

    Prompt promptObject = new Prompt(prompt, options);
    ChatResponse response = chatModel.call(promptObject);
    
    return response.getResult().getOutput().getContent();
}
```

> **效果**：此时提问“北京今天天气怎么样？”或“最新一届金球奖得主是谁？”，大模型会自动先调用搜索引擎获取实时网页上下文，再总结输出准确答案，大幅降低幻觉。

---

## 4. 图像生成：通义万相接口 (TongyiWanxiangImageModel)

Spring AI Alibaba 通过 `ImageModel` 抽象接口接入了阿里官方的\*\*“通义万相”\*\*文生图大模型。

### 4.1 代码示例：文生图接口

```java
@RestController
@RequestMapping("/ai/image")
public class ImageGenController {

    private final ImageModel imageModel;

    public ImageGenController(ImageModel imageModel) {
        this.imageModel = imageModel;
    }

    @GetMapping("/generate")
    public String generateImage(@RequestParam String prompt) {
        
        // 构建生图配置
        ImagePrompt imagePrompt = new ImagePrompt(prompt,
                DashScopeImageOptions.builder()
                        .model("wanx-v1") // 指定万相 v1 版本
                        .n(1)             // 生成 1 张图片
                        .height(1024)     // 分辨率高宽
                        .width(1024)
                        .build());
        
        ImageResponse response = imageModel.call(imagePrompt);
        
        // 返回生成图片的 URL 地址
        return response.getResult().getOutput().getUrl();
    }
}
```

---

## 课后思考与作业

1. 开启通义千问大模型的 `enableSearch(true)`（联网搜索）后，其内部执行经历了哪些过程？它与我们自己写一个 Tool 去爬取百度/谷歌搜索相比，有哪些优势？
2. 试想一下：在生成图片时，如果用户的 prompt 包含违规内容，通义万相大模型会在哪一层进行拦截？我们该如何在微服务网关层面做前置安全校验？