# 高级 Agent 规划与 ReAct 推理模式

在传统的大模型（LLM）对话中，模型仅仅扮演着“被动回答者”的角色。然而，随着智能体（Agent）技术的发展，我们希望模型能够成为“主动执行者”与“自主决策者”：能够根据用户的复杂目标，自动规划执行路径、选择合适的工具、观察执行结果并动态修正下一步决策，直到最终达成目标。

本节课我们将深入学习智能体自主规划的核心思想——**ReAct（Reason + Action）推理模式**，剖析其底层的认知科学机制与经典的“思维-行动-观察”闭环，并结合 Spring AI 的函数调用（Function Calling）生命周期，探讨现代大模型如何利用 API 原生能力低延迟地驱动自主 Agent。

---

## 1. 什么是 ReAct 推理模式？

**ReAct（Reasoning and Acting）** 模式由 Yao 等人于 2022 年提出。其核心思想是：**将大模型的“逻辑推理（Reasoning）”与外部世界的“行动工具（Acting）”进行协同融合。**

在大脑思考过程中：
* **Reasoning（推理）**：帮助模型维护全局目标、分析当前局势、决定下一步动作并更新记忆；
* **Acting（行动）**：帮助模型与真实世界物理交互，通过执行 API、读写数据库、联网检索等动作获取最新的客观事实（Observation）。

### 1.1 经典的 ReAct 推理回路 (Thought-Action-Observation)

```
        ┌────────────────────────────────────────────────────────┐
        │                 用户提问: 复杂多步骤诉求                │
        └───────────────────────────┬────────────────────────────┘
                                    ▼
    ┌────────────────────────────────────────────────────────────────┐
    │ 循环体：                                                        │
    │                                                                │
    │  1. 思维 (Thought) ──> 分析当前现状，规划下一步去干什么          │
    │                          │                                     │
    │                          ▼                                     │
    │  2. 行动 (Action)  ──> 决定调用具体的工具及入参                  │
    │                          │                                     │
    │                          ▼                                     │
    │  3. 观察 (Observation) ➔ 获得工具返回的真实数据/报错结果        │
    │                          │                                     │
    │                          └─ (回到第1步循环，直到目标达成) ─────┘
    └───────────────────────────┬────────────────────────────────────┘
                                ▼
        ┌────────────────────────────────────────────────────────┐
        │                  最终回答 (Final Answer)                │
        └────────────────────────────────────────────────────────┘
```

### 1.2 实例：ReAct 推理轨迹（Trace）演练

**用户提问**：*“北京今天下雨吗？我需要带伞出门吗？顺便帮我用等额本息计算一下 100 万、30 年、4.2% 年利率的房贷月供是多少。”*

1. **Thought 1**：用户有两个诉求。一是北京今天的天气和雨伞建议，二是房贷月供计算。我需要先查询北京的天气，然后调用房贷计算器。
2. **Action 1**：调用工具 `weather_query`，入参：`{"location": "北京"}`。
3. **Observation 1**：`【实时天气结果】：北京，大雨，温度 15°C，降水量 25mm。`
4. **Thought 2**：北京目前正在下大雨，用户出门必须带雨伞。接下来，我需要利用贷款计算器来计算月供。
5. **Action 2**：调用工具 `loan_interest_calculator`，入参：`{"principal": 1000000, "annualRatePercent": 4.2, "termMonths": 360, "repayType": 1}`。
6. **Observation 2**：`【贷款计算结果 (等额本息)】：月供 4,890.17 元，总利息 760,460.88 元。`
7. **Thought 3**：我已经获取了所有的必要事实。北京有大雨（建议带伞），房贷月供为 4890.17 元。我可以给出最终的回答了。
8. **Final Answer**：*“北京今天正在下大雨（温度 15°C），出门请务必带伞。此外，关于您的房贷计算，100 万本金、30 年（360期）、年利率 4.2% 在等额本息还款方式下，您的每月月供为固定 4,890.17 元，总利息为 760,460.88 元。”*

---

## 2. 从“提示词 Prompt 驱动”到“API 原生 Function Calling”

在 Agent 技术发展早期，大模型没有原生函数调用接口。开发者必须通过非常复杂的 **Prompt Engineering（提示词工程）** 强行约束模型的输出格式：

```text
你必须严格按照以下格式回答：
Thought: 思考过程
Action: 工具名称[参数]
观察结果将在此处填充...
```
随后，Java/Python 后端需要使用极度脆弱的正则表达式去解析大模型吐出的文本，提取出 `Action` 并反射执行，最后再拼装成字符串喂回大模型。这种方式容易因为大模型多吐了一个空格或换行而导致 Regex 解析崩溃。

### 2.1 现代 API 原生 Function Calling 推理闭环

现代大模型（如 DeepSeek, GPT-4, 通义千问）在底层直接支持了原生 **Function Calling** 协议。
* **流程**：后端将注册的工具定义（JSON Schema）伴随请求发送给大模型。
* **大模型决策**：大模型如果判定需要调用工具，会在输出响应中携带 `finish_reason: tool_calls` 标志和工具调用 ID 列表。
* **框架自动装配**：以 Spring AI 为例，其内部集成的 `StreamingChatModel` 或 `ChatModel` 客户端会自动捕获这一标志，**在 Java 内存里自动执行对应的工具回调（`ToolCallback`），并自动把执行结果（`Observation`）作为新一轮对话历史无感发送给模型**，直到大模型返回最终的文本结果。

---

## 3. Spring AI 核心工具服务与动态解析机制

在我们的智能体系统中，工具的动态解析与校验由 [AiToolServiceImpl.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/service/impl/AiToolServiceImpl.java) 实现：

```java
@Service
@Validated
public class AiToolServiceImpl implements AiToolService {

    @Resource
    private AiToolMapper toolMapper;

    // 🛡️ 核心依赖：Spring AI 的工具回调解析器
    @Resource
    private ToolCallbackResolver toolCallbackResolver;

    @Override
    public Long createTool(AiToolSaveReqVO createReqVO) {
        // 🛡️ 安全防线：在工具创建落盘前，强行校验工具名称是否已被 Spring 容器声明注册
        validateToolNameExists(createReqVO.getName());

        AiTool tool = BeanUtils.toBean(createReqVO, AiTool.class);
        toolMapper.insert(tool);
        return tool.getId();
    }

    private void validateToolNameExists(String name) {
        // 利用解析器尝试动态获取 Spring AI 体系中注册的 ToolCallback
        ToolCallback toolCallback = toolCallbackResolver.resolve(name);
        
        // 如果在 Spring 容器中找不到该注解 @Tool(name = "xxx") 的 Bean，直接抛出异常
        if (toolCallback == null) {
            throw exception(TOOL_NAME_NOT_EXISTS, name);
        }
    }
}
```

### 3.1 核心设计原理

1. **`@Tool` 动态扫描**：我们在 Java 方法上声明 `@Tool(name = "weather_query", description = "...")` 后，Spring AI 的 `MethodToolCallbackProvider` 会在系统启动时自动将这些方法包装为 `ToolCallback` 实例注册进容器。
2. **`ToolCallbackResolver` 职责**：负责在运行时，根据大模型预测返回的工具名称字符串（如 `"weather_query"`），动态匹配出具体的 `ToolCallback` 实例。这允许我们在后台控制台动态地“开启”或“关闭”某个聊天角色（Role）对特定工具的使用权限，实现了灵活的工具访问控制（RBAC for Tools）。

---

