# 智能体 Planning 规划理论体系、五大核心要素

> 在前面的课程中，我们已经陆续学习了 **RAG 知识库检索** 与 **三层混合记忆系统（Redis 短期滑动窗口 + MySQL 冷数据 + Qdrant 长期向量记忆）**。
> 从本节课开始，我们将按照 **“认识 Planning 规划 ➔ 拆解 Planning 五大核心要素 ➔ 完成单 Agent 全能力拼图 ➔ 进阶 Agent 自主任务执行与 ReAct 范式深度实现 ➔ 升维至多 Agent 协作体系与有向图工作流编排”** 的渐进式脉络，带大家完成从普通对话机器人到企业级智能体系统的完整蜕变！
>
> **本节课核心目标**：
> 1. 彻底讲透 **什么是智能体 Planning（规划）**，为什么没有 Planning 的大模型只是“提线木偶”；
> 2. 深度拆解 **Planning 的五大核心构成要素**（任务分解、推理搜索策略、自我反思修正、状态记忆协同、终止收敛边界）；
> 3. 将 Planning 与项目已有的角色人设（Profile）、知识库（RAG）、长短期记忆（Memory）、工具集（Tools）正式合龙，**完成一个完整“满配单 Agent（Single Agent）”的终极能力拼图与架构设计**！

---

## 1. 全面认识 Planning：为什么普通大模型对话算不上真正的智能体？

### 1.1 从认知科学的“快思考与慢思考”说起

我们先思考一个日常使用大模型时经常遇到的问题：
当你在网页上问普通大模型：*“帮我写一个贪吃蛇小游戏”*，它能在 3 秒内顺畅地吐出一段代码；但如果你问它：*“请帮我调研本公司今年 Q1 华东区销售额下降的原因，核对库存积压明细，测算清仓折扣方案对毛利率的影响，并输出一份带数据支撑的整改报告”*，普通的单轮聊天往往会直接傻眼，要么胡编乱造，要么只回答其中一小点就草草收场。为什么？

诺贝尔经济学奖得主丹尼尔·卡尼曼（Daniel Kahneman）在《思考，快与慢》中将人类的认知系统分为两套模式，这恰恰对应了大模型向智能体演进的两个阶段：

```
┌───────────────────────────────────────────────────────────────────────────────┐
│                人类认知双系统 vs. 大模型智能体演进对照                         │
├───────────────────────────────────────┬───────────────────────────────────────┤
│   系统 1：快思考 (Fast Thinking)       │   系统 2：慢思考 (Slow Thinking)       │
├───────────────────────────────────────┼───────────────────────────────────────┤
│ • 人类特征：直觉式、无意识、条件反射   │ • 人类特征：前额叶主导、审慎拆解、逻辑推理│
│ • 对应案例：脱口而出 "1 + 1 = 2"       │ • 对应案例：筹办一场 500 人的跨国技术峰会│
│ • AI 对应：传统单次 LLM 对话流         │ • AI 对应：带 Planning 规划的智能体   │
│   (Input Prompt ──> Next Token 输出)   │   (拆解目标 ➔ 分步验证 ➔ 反思修正 ➔ 收敛)│
└───────────────────────────────────────┴───────────────────────────────────────┘
```

* **没有 Planning 的普通 LLM 调用（快思考）**：
  - 本质是**自回归概率预测（Next-Token Prediction）**。模型拿到用户的输入后，不经过全局蓝图设计，从第一个字开始往后“凭直觉接龙”。
  - 面对简单问答（如翻译、写短诗、单点知识查询），“快思考”表现极佳；但面对**跨领域、长链路、多约束、强依赖外部实时数据**的复杂目标时，缺乏全局规划的“快思考”必然会导致**逻辑断层、遗漏关键步骤、或者在中途迷失目标（Goal Drift）**。
* **引入 Planning 后的智能体（慢思考）**：
  - **Planning（规划）就是智能体的“前额叶皮层”**。
  - 它强制大模型在真正动手执行或输出结论之前，先进入**“战略筹划期”**：把一个庞大、模糊的宏观目标（Goal），转化为一系列清晰、有序、可验证、可回溯的子任务序列（Action Plan），并在执行过程中根据客观反馈不断动态修正路线，直到最终达成目标。

---

### 1.2 核心定义：到底什么是智能体中的 Planning？

在人工智能与 Agent 工程领域，**Planning（规划）** 的严格定义是：
> **智能体为了从“当前初始状态（Initial State）”抵达“用户期望的目标状态（Goal State）”，在行动前及行动中自主进行的：子目标拆解（Decomposition）、路径搜索与排序（Scheduling）、执行过程监控（Monitoring）以及基于反馈的动态调整（Re-planning）的全套认知机制。**

我们可以通过下面的对比表格，直观理解“无 Planning”与“有 Planning”的核心差异：

| 对比维度 | 普通大模型应答 (No Planning) | 具备 Planning 能力的智能体 |
| :--- | :--- | :--- |
| **面对复杂指令的第一反应** | 立刻开始生成最终回答文本 | **先停下来列提纲（生成结构化 TODO 任务清单）** |
| **对任务依赖关系的处理** | 混乱，经常在还没拿到前置数据时就瞎猜结论 | **严格遵循拓扑顺序**（先查基础数据 ➔ 再代入公式计算 ➔ 最后汇总） |
| **遇到中途阻碍/报错时** | 直接向用户报错，或假装没报错编造幻觉数据 | **触发自我反思（Reflection）**，动态修改后续计划或换一条路重试 |
| **上下文视野** | 局部视野，容易被长文本带偏而忘掉后半截问题 | **全局账本视野**，时刻对照初始 Goal 检查哪些做了、哪些没做 |
| **可解释性与用户体验** | 黑盒一次性吐字，过程不可控 | **白盒透明**，用户可清晰看到每一步的思考计划与完成进度 |

---

## 2. 深度拆解：构建智能体 Planning 的五大核心要素

很多初学者以为：*“Planning 不就是在 Prompt 里加一句‘请你一步一步思考’吗？”*
远远不止。在工业级 Agent 架构中，一个健壮的 Planning 系统绝不是一句简单的提示词，而是由 **五大核心要素（The 5 Pillars of Agentic Planning）** 严密咬合而成的工程体系。下面我们逐一深度拆解：

```
                    ┌─────────────────────────────────────────┐
                    │      智能体 Planning 五大核心要素        │
                    └────────────────────┬────────────────────┘
         ┌───────────────┬───────────────┼───────────────┬───────────────┐
         ▼               ▼               ▼               ▼               ▼
   【要素一】       【要素二】       【要素三】       【要素四】       【要素五】
  任务分解与依赖   推理与路径搜索   自我反思与重规划  状态账本与记忆   终止收敛与安全
 (Decomposition) (Search & CoT/ToT) (Reflection)   (State & Memory) (Termination)
```

---

### 🧩 要素一：目标理解与任务分解（Task Decomposition & Dependency Modeling）

**“把大象装进冰箱需要几步？”——这就是任务分解的本质。**
当用户抛出一个复杂的宏观目标 $G$ 时，Planning 的第一步是利用分治思想（Divide and Conquer），将 $G$ 拆解为包含 $N$ 个原子子任务（Sub-tasks）的集合：$T = \{t_1, t_2, \dots, t_n\}$。

#### 1. 两种经典的分解拓扑结构
在工程设计中，子任务之间的依赖关系主要有两种形态：

```
  【形态 A：线性序列拆解 (Sequential Plan)】
   [ Step 1: 搜集法规 ] ──> [ Step 2: 查询薪资 ] ──> [ Step 3: 核算赔偿 ] ──> [ Step 4: 撰写报告 ]
   • 特点：后一步强依赖前一步的产出，结构最简单，适合 80% 的单 Agent 业务场景。

  【形态 B：有向无环图拆解 (DAG / Parallel Plan)】
                        ┌──> [ Step 2A: 查询张三考勤明细 ] ──┐
   [ Step 1: 识别员工 ] ─┼──> [ Step 2B: 查询张三历史绩效 ] ──┼──> [ Step 3: 综合评定年终奖 ]
                        └──> [ Step 2C: 查询部门奖金包总额 ] ─┘
   • 特点：Step 2A/2B/2C 互不依赖，可并发执行（Scatter-Gather），大幅缩短端到端耗时！
```

#### 2. 任务分解的“黄金颗粒度原则（Granularity Principle）”
在工程实践中，需要重点把控拆解颗粒度：
* ❌ **拆得太粗（Under-decomposition）**：比如把“调研竞品并写出 5000 字分析报告”只拆成 1 步。这等于没拆，模型依然无法有效调度工具。
* ❌ **拆得太碎（Over-decomposition）**：比如把“查询北京今天的气温和湿度”拆成“第1步：打开天气工具”、“第2步：输入北京”、“第3步：提取最高温”、“第4步：提取最低温”、“第5步：提取湿度”。这会导致大模型调用次数翻倍，白白浪费大量 Token 和网络耗时！
* ✅ **工业级黄金法则——“单工具/单认知动作对齐原则”**：
  - **每一个拆解出来的原子子任务 $t_i$，应当恰好对应一次外部工具调用（Tool Call）或一次独立的逻辑归纳推理**；
  - 对于绝大多数企业级单 Agent 任务，将子任务数量控制在 **$2 \sim 6$ 步** 是准确率与性价比（ROI）最高的区间！

#### 3. 结构化计划协议（Structured Plan Schema）
为了让 Java 后端代码能够读懂并追踪大模型拆出来的计划，我们**严禁让模型输出散文式的计划**，而是必须要求模型输出带强类型约束的 **JSON 计划结构**：
```json
[
  {
    "step": 1,
    "name": "查询2026年最新劳动合同法关于经济补偿金（N+1）的计算基数上限",
    "dependsOn": [],
    "expectedTool": "web_search",
    "acceptanceCriteria": "获取到明确的社平工资3倍封顶数值及年限上限规定"
  },
  {
    "step": 2,
    "name": "从HR数据库中查询员工张三的入职日期与离职前12个月平均薪资",
    "dependsOn": [1],
    "expectedTool": "employee_db_query",
    "acceptanceCriteria": "获取到准确的入职年份、工龄及月均工资数字"
  }
]
```
> 📌 **设计要点**：注意上面的 `"acceptanceCriteria"`（验收标准）字段。在拆解任务时就让模型同时定义好“这一步怎样才算成功”，能为后面的要素三（自我反思）提供精准的判断依据。

---

### 🧩 要素二：推理与路径搜索策略（Reasoning & Search Strategies）

大模型在进行规划时，底层究竟是怎么“想出”这条路径的？学术界与工业界演进出了四大核心推理搜索范式，下面我们理清它们的演进关系与适用边界：

```
  【1. CoT 思维链】         【2. Plan-and-Solve】       【3. ToT 思维树】         【4. GoT 思维图】
     (边想边走)               (先列全局提纲再走)         (多分支探索与剪枝)        (网状聚合与回溯)
       Input                     InputGoal                    Root                    Root
         │                           │                       /  |  \                 /    \
      Thought 1                [ Global Plan ]             T1a T1b T1c             T1a    T1b
         │                    (t1 -> t2 -> t3)             /     \   ✗               \    /
      Thought 2                      │                   T2a     T2b                Merged T2
         │                      Execute t1...             ✓       ✗                     │
      Answer                     Final Answer                                        Answer
```

#### 1. Chain-of-Thought (CoT，思维链 —— Wei et al., 2022)
* **核心机制**：通过 Few-shot 示例或 Zero-shot 提示词（`Let's think step by step`），引导模型在输出最终答案前，先生成一连串中间推理步骤。
* **局限性**：CoT 是**一次性单向生成**的，它在生成第 1 步时并没有全局计划表，且一旦第 2 步算错了，后面步步皆错，无法中途停下来调外部工具或回退重算。

#### 2. Plan-and-Solve (PS，先规划后求解 —— Wang et al., 2023)
* **核心机制**：为了克服 CoT“走一步看一步”的短视，PS 范式将过程显式切分为两个阶段：
  - **Planning Phase**：`First, let's devise a plan to divide the problem into smaller subtasks.`（先不动手算，只输出全局任务大纲）；
  - **Solving Phase**：严格按照大纲逐项求解。
* **工程地位**：这是目前**企业级 Java 智能体落地最广泛、最稳定**的基础规划范式！

#### 3. Tree of Thoughts (ToT，思维树 —— Yao et al., 2023)
* **核心机制**：当面对极高难度的规划问题（如 24 点游戏、复杂算法设计、战略博弈）时，单条路径很容易走入死胡同。ToT 允许模型在每一步同时发散生成 $k$ 个候选方案（Branches），然后调用评估函数（Evaluator Prompt）对每个分支打分（“极有希望 / 尚可 / 死胡同”），利用 **BFS（广度优先）或 DFS（深度优先）算法** 进行搜索与剪枝回溯（Backtracking）。
* **工程权衡**：ToT 的推理质量极高，但 **Token 消耗和耗时是普通规划的 $5 \sim 20$ 倍**！因此生产环境仅用于高价值离线分析，不用于实时在线对话。

#### 4. Graph of Thoughts (GoT，思维图 —— Besta et al., 2024)
* **核心机制**：将思维树进一步泛化为任意有向图，不仅支持分支发散，还支持将多条独立思考路径的优秀成果**合并聚合（Aggregation）**以及**循环精炼（Looping Refinement）**——这正是我们后续即将深入实战的 **有向图状态机（Agentic Graph）** 的理论源头！

---

### 🧩 要素三：自我反思与动态重规划（Reflection, Self-Criticism & Dynamic Re-planning）

> 💡 **核心理念**：没有反思能力的规划，只是一段死板的批处理脚本；只有具备了自我反思（Reflection）与动态重规划（Re-planning），智能体才真正拥有了应对真实复杂世界的韧性。

在真实生产环境中，初始制定的计划（Initial Plan）有 **50% 以上的概率无法一帆风顺地走完**：
- 可能某个外部 API 超时报错了；
- 可能搜出来的知识库文档里根本没有想要的数据；
- 可能第 1 步查出来的事实，直接推翻了第 2、3 步的前提假设！

因此，Planning 的第三个核心要素是引入 **Critic / Reflector（批评与反思机制，源自 Shinn et al. 提出的 Reflexion 框架）**：

#### 1. 反思器的三重拷问（The 3 Questions of Reflection）
每当单步子任务 $t_i$ 执行完毕并拿到结果 $O_i$ 后，反思要素必须立即对该结果进行三重审查：
1. **有效性审查（Validity Check）**：*“本次执行拿到真实有效的数据了吗？还是返回了空值、报错堆栈或答非所问的废话？”*
2. **完备性审查（Sufficiency Check）**：*“对照要素一中定下的 `acceptanceCriteria`（验收标准），这一步的目标彻底达标了吗？现有的累积事实是否已经提前满足了用户的全局目标 $G$？”*
3. **假设一致性审查（Assumption Check）**：*“这一步得出的新事实，有没有推翻后面尚未执行的待办任务（$t_{i+1} \dots t_n$）的前提假设？”*

#### 2. 基于反思结果的四路状态转移决策
根据上述三重拷问，Planning 控制器会做出四种截然不同的动态调度决策：

```
                     [ 子任务 t_i 执行完毕，获得产出 O_i ]
                                      │
                                      ▼
                     ┌─────────────────────────────────┐
                     │   Reflector 自我反思与质量审查   │
                     └────────────────┬────────────────┘
            ┌──────────────────┬──────┴──────┬──────────────────┐
            ▼                  ▼             ▼                  ▼
     【1. PASS 放行】   【2. RETRY 重试】 【3. REPLAN 重规划】 【4. EARLY_STOP】
     本步达标，标记为    参数有误或偶发   新发现推翻原假设！    现有事实已100%满足
     DONE，提炼摘要后    失败，修正入参   动态修剪/替换队列中   全局Goal，跳过剩余
     推进下一步 t_{i+1}  后原地重跑 t_i   剩余的 TODO 任务！    冗余步骤直接去总结！
```

---

### 🧩 要素四：规划状态账本与记忆协同（State Ledger & Memory Synergy）

Planning 绝不是孤立存在的，它必须与我们前面学过的**三层记忆系统**以及一个专门的 **规划状态账本（Plan State Ledger）** 深度协同！

#### 1. 为什么要维护独立的“规划状态账本（State Ledger）”？
如果把子任务清单只写在自然语言对话历史里，经过 3~4 轮工具调用后，几千字的工具返回报文就会把最初的计划冲刷到上下文最顶部，引发大模型著名的 **“中间迷失（Lost in the Middle）”** 现象——模型聊着聊着就忘了自己做到第几步了。

因此，工程上必须在 Java 内存中（或数据库里）维护一个结构化的**状态账本对象（`PlanState`）**，实时追踪每个子任务的状态流转：
* `TODO`（待执行） ➔ `RUNNING`（执行中） ➔ `DONE`（已完成并通过反思） / `FAILED`（重试后仍失败） / `SKIPPED`（因重规划被废弃）。

#### 2. Planning 与三层记忆的双向赋能机制
* **记忆赋能规划（Memory-Augmented Planning）**：
  - 在**任务分解阶段（Planner）**，先从 **Redis 短期记忆** 中读取用户刚才的对话上下文（解析代词指代，如“帮我按刚才说的利率重算一遍”），并从 **Qdrant 长期向量记忆** 中召回用户的历史偏好与历史成功经验（Episodic Memory，例如用户偏好的报告格式），让拆解出的计划一开始就精准贴合用户意图！
* **规划沉淀记忆（Plan-to-Memory Compression）**：
  - 在**单步执行阶段**，如果每一步工具返回的几千字原始报文（Raw Observation）都塞进上下文，第 4 步就会 Token 爆舱。
  - 因此，我们利用 **工作记忆摘要机制（Working Memory Compression）**：每完成一步，只将该步压缩提炼后的 **100~150 字核心结论（Key Takeaway）** 记入状态账本向后传递；等整个规划圆满结束后，再通过异步线程将最终的 `User Goal + Final Answer` 向量化写入 Qdrant 长期记忆！

---

### 🧩 要素五：终止收敛条件与安全护栏（Termination Criteria & Safety Guardrails）

Planning 的最后一个核心要素，是回答 **“什么时候必须停下来？”**。
一个只懂启动、不懂何时刹车停止的规划器，在生产环境中就是一颗随时会引爆公司账单的定时炸弹。

工业级 Planning 必须同时配置 **四道收敛与制动防线**：
1. **正向目标收敛（Goal Satisfaction）**：所有子任务状态均为 `DONE`，或反思器触发 `EARLY_STOP`（提前达成目标），正常进入终态总结阶段；
2. **硬性最大迭代熔断（Max Iterations Circuit Breaker）**：强制设定全局最大循环步数（如 `MAX_ITERATIONS = 8`）与单步最大重试次数（`MAX_RETRIES = 1`）。一旦超限，Java 代码无条件强制中断循环，汇总已有部分事实做降级回复；
3. **Token 与耗时预算熔断（Budget & Timeout Guardrail）**：设置单次规划任务的最高 Token 消耗上限（如 `32,000 Tokens`）或最大墙钟时间（如 `60 秒`），超时立即优雅降级；
4. **高危动作人工挂起（Human-in-the-Loop Gate）**：当规划出的子任务触及高风险敏感边界（如修改生产数据、大额转账、外发通知）时，规划器不得自作主张执行，必须主动暂停挂起，等待人类授权確認。

---

## 3. 单 Agent 的能力大圆满：集齐四大神装，完成单体智能体全景架构！

学完了 Planning 的基本概念与五大核心要素后，现在让我们站在全局高度，迎来一个里程碑式的时刻——**将前面所学的全部模块拼合在一起，完成一个真正意义上的“满配单 Agent（Complete Single Agent）”！**

### 3.1 单 Agent 终极能力拼图全景图

OpenAI Lillian Weng 提出的经典单 Agent 四大支柱（**Profile/RAG + Memory + Tools + Planning**），在我们当前的 `agent-admin` 项目中已经实现了 **100% 源码级严丝合缝的落地映射**：

```
┌───────────────────────────────────────────────────────────────────────────────────────┐
│                   本项目【满配单 Agent (Single Agent)】终极架构全景图                  │
├───────────────────────────────────────────────────────────────────────────────────────┤
│                                                                                       │
│                         👤 用户输入复杂目标 (User Goal / Query)                        │
│                                            │                                          │
│                                            ▼                                          │
│   ┌───────────────────────────────────────────────────────────────────────────────┐   │
│   │ 1. 角色人设与私域知识层 (Profile & RAG —— 已完成)                              │   │
│   │ • 角色设定：AiChatRole (定制专属 System Prompt、模型参数 Temperature/TopP)    │   │
│   │ • 知识外挂：AiKnowledgeServiceImpl (Qdrant 向量检索 + 全文检索 + Rerank 重排)  │   │
│   └────────────────────────────────────────┬──────────────────────────────────────┘   │
│                                            │                                          │
│                                            ▼                                          │
│   ┌───────────────────────────────────────────────────────────────────────────────┐   │
│   │ 2. 三层混合记忆系统层 (Hybrid Memory —— 已完成)                                │   │
│   │ • 短期记忆：Redis 滑动窗口缓存 (chat:history:{conversationId}, 最近 N 轮上下文)│   │
│   │ • 中期冷存：MySQL ai_chat_message 历史明细表 + DbHistoryMemoryTool            │   │
│   │ • 长期记忆：AiVectorMemoryServiceImpl (@Async 异步问答对向量化 + Qdrant 召回)  │   │
│   └────────────────────────────────────────┬──────────────────────────────────────┘   │
│                                            │ (注入人设、知识与记忆背景)                │
│                                            ▼                                          │
│   ┌───────────────────────────────────────────────────────────────────────────────┐   │
│   │ 🧠 3. 前额叶核心：Planning 规划控制中心 (本课核心补齐！)                       │   │
│   │                                                                               │   │
│   │   [要素一/二: 任务分解 Planner] ──> 生成结构化任务账本 List<PlanTask> (要素四) │   │
│   │                 │                                                             │   │
│   │                 ▼                                                             │   │
│   │   ┌──> [渐进式单步调度器 Step Scheduler] <────────────────────────┐           │   │
│   │   │             │                                                 │           │   │
│   │   │             ▼ (调用下方第4层：工具手脚)                        │           │   │
│   │   │    [获取外部环境真实反馈 Raw Observation]                      │           │   │
│   │   │             │                                                 │           │   │
│   │   │             ▼                                                 │           │   │
│   │   │    [要素三: 自我反思与重规划器 Reflector]                      │           │   │
│   │   │    • 提炼 150 字高密度摘要 (keyTakeaway) 写入状态账本          │           │   │
│   │   │    • 动态决策：PASS / RETRY / REPLAN (修改剩余 TODO)           │           │   │
│   │   │             │                                                 │           │   │
│   │   └─────────────┴─── (要素五: 仍有 TODO 且未触发 MAX_ITERATIONS) ─┘           │   │
│   └────────────────────────────────────────┬──────────────────────────────────────┘   │
│                                            │ ▲                                        │
│                             调度工具执行   │ │   返回客观结果 (Observation)           │
│                                            ▼ │                                        │
│   ┌───────────────────────────────────────────────────────────────────────────────┐   │
│   │ 🛠️ 4. 外部行动与工具执行层 (Tools & Actions)                                  │   │
│   │ • 本地工具：AiToolServiceImpl + @Tool 注解 + ToolCallbackResolver 动态解析     │   │
│   │ • 扩展能力：联网搜索 (WebSearch) + MCP 外部协议工具 + 动态 Skill 沙箱          │   │
│   └───────────────────────────────────────────────────────────────────────────────┘   │
│                                            │                                          │
│                                            ▼ (所有子任务 DONE，终态汇总)               │
│                     🏁 Summarizer 流式输出最终报告 + 异步沉淀长期记忆                  │
└───────────────────────────────────────────────────────────────────────────────────────┘
```

---

### 3.2 单 Agent 规划核心数据模型设计（`PlanState` + `PlanTask` + `ReflectionResult`）

为了让我们的单 Agent 正式具备上述 **Planning 五大核心要素**，我们在项目的 `com.szb.agent.admin.domain.plan` 包下设计三个高内聚的核心领域模型，将五大要素逐一落到代码字段上：

#### （1）子任务状态模型 `PlanTask.java`（对应要素一：任务分解 & 要素四：状态追踪）
```java
package com.szb.agent.admin.domain.plan;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 单 Agent 规划子任务模型（承载要素一：任务分解 与 要素四：单步状态账本）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanTask implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 步骤序号 (1, 2, 3...) */
    private Integer step;

    /** 子任务清晰具体的执行目标描述 */
    private String name;

    /** 依赖的前置步骤序号列表 (支持线性与 DAG 依赖表达) */
    private List<Integer> dependsOn;

    /** 预期调用的工具名称 (如 "web_search", "calculator"，若纯推理则为 "NONE") */
    private String toolName;

    /** 该步骤的验收标准 (Acceptance Criteria，供 Reflector 对照审查) */
    private String acceptanceCriteria;

    /**
     * 任务状态流转枚举:
     * - TODO: 待执行
     * - RUNNING: 正在执行
     * - DONE: 执行成功并通过反思审查
     * - FAILED: 超过单步重试上限仍失败
     * - SKIPPED: 因动态重规划被修剪跳过
     */
    @Builder.Default
    private String status = "TODO";

    /** 工具或模型返回的原始输出 (Raw Observation，可能长达数千字) */
    private String rawResult;

    /** 经 Reflector 压缩提炼后的 150 字核心事实摘要 (Working Memory Compression，防爆舱) */
    private String summaryResult;

    /** 反思审查评语 */
    private String reflection;

    /** 当前步骤已原地重试次数 (对应要素五：防单步死循环) */
    @Builder.Default
    private Integer retryCount = 0;
}
```

#### （2）反思与重规划决策模型 `ReflectionResult.java`（对应要素三：自我反思 & 要素五：提前收敛）
```java
package com.szb.agent.admin.domain.plan;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 自我反思与动态重规划评估结果模型（承载要素三：Reflection & Re-planning）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReflectionResult implements Serializable {

    /** 1. 有效性审查：当前步骤执行结果是否满足 acceptanceCriteria */
    private Boolean passed;

    /** 2. 记忆压缩：提炼出 150 字以内的核心事实结论 (Key Takeaway)，供后续步骤引用 */
    private String keyTakeaway;

    /** 3. 审查简评 (用于向前端 SSE 实时展示反思过程) */
    private String reason;

    /** 4. 完备性审查：当前已收集的事实是否已提前 100% 满足用户全局目标 (支持 Early Stop) */
    @Builder.Default
    private Boolean goalAchievedEarly = false;

    /** 5. 假设一致性审查：本步新发现是否推翻了后续计划，需要触发动态重规划 (Re-planning) */
    @Builder.Default
    private Boolean needReplan = false;

    /** 当 needReplan = true 时，由模型重新生成的后续替代子任务列表 */
    private List<PlanTask> newRemainingTasks;
}
```

#### （3）单 Agent 全局规划状态账本 `SingleAgentPlanState.java`（对应要素四 & 要素五）
```java
package com.szb.agent.admin.domain.plan;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 单 Agent 全局规划状态账本（承载要素四：状态记忆协同 与 要素五：安全熔断边界）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SingleAgentPlanState implements Serializable {

    /** 用户的初始宏观目标 */
    private String userGoal;

    /** 融合了短期 Redis 记忆与长期 Qdrant 记忆的上下文背景 */
    private String memoryContext;

    /** 动态维护的子任务池 */
    @Builder.Default
    private List<PlanTask> taskPool = new ArrayList<>();

    /** 当前已执行的全局循环步数 */
    @Builder.Default
    private Integer currentIteration = 0;

    /** 全局硬性最大迭代步数阈值 (默认 8 步，防死循环烧 Token) */
    @Builder.Default
    private Integer maxIterations = 8;

    /** 判断队列中是否还有待办子任务 */
    public boolean hasPendingTasks() {
        return taskPool.stream().anyMatch(t -> "TODO".equalsIgnoreCase(t.getStatus()));
    }

    /** 提取所有已完成步骤的高密度事实摘要（作为下一步的精简上下文） */
    public String buildCompletedFactsSummary() {
        return taskPool.stream()
                .filter(t -> "DONE".equalsIgnoreCase(t.getStatus()) || "FAILED".equalsIgnoreCase(t.getStatus()))
                .map(t -> String.format("- [Step %d: %s] (%s) ➔ 核心结论：%s",
                        t.getStep(), t.getName(), t.getStatus(), t.getSummaryResult()))
                .collect(Collectors.joining("\n"));
    }
}
```

---

## 4. 本课总结与下一课导读

通过本节课的深入学习，我们完成了从“普通对话模型”向“完整单 Agent”的关键理论与架构跨越：

1. **建立了 Planning 的核心认知**：明白了 Planning 是智能体的“系统 2（慢思考）”与前额叶皮层，解决了单轮生成中的逻辑断层与目标漂移问题；
2. **吃透了 Planning 的五大核心要素**：
   - **要素一（任务分解）**：线性 vs. DAG 拆解、单工具对齐的黄金颗粒度原则、以及带 `acceptanceCriteria` 的结构化 JSON 协议；
   - **要素二（推理搜索）**：CoT ➔ Plan-and-Solve ➔ ToT ➔ GoT 四大推理范式的演进与选型；
   - **要素三（自我反思）**：有效性、完备性、假设一致性三重审查与 `PASS / RETRY / REPLAN / EARLY_STOP` 四路动态调整；
   - **要素四（状态与记忆协同）**：结构化状态账本（`SingleAgentPlanState`）与三层记忆的双向赋能及 150 字摘要压缩；
   - **要素五（收敛与护栏）**：最大迭代步数熔断、单步重试限制与预算控制。
3. **完成了单 Agent 的能力构建**：将 **Profile/RAG + Memory + Tools + Planning** 四大模块完整合龙。

> **下一课核心思考命题**：
> 现在，我们的单 Agent 已经拥有了完整的四大能力蓝图与状态账本模型。但是：
> 1. **如何让这个单 Agent 真正“自己动起来”？** 即如何实现脱离人工一步一催的 **Agent 自主任务执行（Autonomous Task Execution）** 完整闭环，并攻克生产环境下的 4 大踩坑盲区？
> 2. **在执行每一个具体的子任务 $t_i$ 时，底层是如何驱动大模型思考并调用工具的？** 这就引出了智能体执行层最核心的基石范式——**ReAct（Reasoning + Acting）范式**！
> 3. **宏观的 Planning（先规划后求解）与微观的 ReAct（边思考边行动）是如何像“战略司令部”与“特种突击队”一样结合并在 Java 代码中落地的？**
>
> 在下一节课中，我们将深入 **Agent 自主任务执行与 ReAct 范式的剖析及代码实现**。
