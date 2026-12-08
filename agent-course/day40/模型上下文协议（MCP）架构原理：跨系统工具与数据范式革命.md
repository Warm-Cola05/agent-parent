# 模型上下文协议（MCP）架构原理与体系深度解析：跨系统工具与数据范式革命

在前面的课程中，我们学习了如何通过 `@Tool` 注解静态声明 Java 函数工具，以及如何通过 `ai_skill` 数据库动态加载并沙箱执行业务 SOP 与脚本能力（Skills）。然而，当智能体系统需要对接真实企业基础设施（如数据库、Git 仓库、内网 Wiki、外部 SaaS 系统）时，传统的硬编码集成方式面临着严重的架构瓶颈。

2024 年底，Anthropic 联合开源社区正式推出了 **Model Context Protocol（MCP，模型上下文协议）**。MCP 的诞生被誉为 AI 智能体生态的“USB-C 标准接口”，它打破了不同模型、不同智能体框架与外部系统之间的孤岛。

本节课将全面解密 MCP 的底层架构原理、通信协议栈、三大核心原语以及 Stdio / SSE 两种传输层实现，并通过企业级生产案例深入分析 MCP Server 的构建与 Client 动态路由闭环机制。

---

## 1. 为什么需要 MCP？从“N × M 适配灾难”到开放连接标准

### 1.1 传统 Agent 集成的核心痛点

在 MCP 出现之前，智能体连接外部世界采用的是点对点（Point-to-Point）定制开发模式：

```
┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│  LangChain   │     │  Spring AI   │     │ Claude / IDE │
└──────┬───────┘     └──────┬───────┘     └──────┬───────┘
       │                    │                    │
       ▼                    ▼                    ▼
   [定制工具包]          [定制工具包]          [定制插件]
       │                    │                    │
       ├────────────────────┼────────────────────┤
       │                    │                    │
       ▼                    ▼                    ▼
┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│  PostgreSQL  │     │  GitHub API  │     │ 本地文件系统 │
└──────────────┘     └──────────────┘     └──────────────┘
```

这种模式在工业化落地中暴露了三大致命缺陷：

1. **$N \times M$ 适配灾难**：若存在 $N$ 个智能体框架（LangChain, Semantic Kernel, Spring AI, AutoGen, Cursor, Claude Desktop）与 $M$ 个外部系统（MySQL, Git, Jira, Slack, S3），整个行业需要开发并维护 $N \times M$ 套相互独立的集成工具包。
2. **只解决“动作调用”，割裂了“数据上下文”**：传统 Function Calling 仅支持输入参数并返回执行结果，无法以标准化方式暴露系统的**只读上下文数据（如文档目录、数据库 Schema）**与**业务提示词资产（Prompts）**。
3. **权限与安全隔离孤岛**：由于缺乏协议级安全握手，每个 Tool 往往直接拥有宿主应用的完整系统权限，极易引发越权读取与物理注入漏洞。

---

### 1.2 MCP 的解耦架构

MCP 规范了一套基于 **JSON-RPC 2.0** 的标准化开放通信协议。无论底层数据源使用何种编程语言开发，只要其遵循规范实现为一个 **MCP Server**，任何支持 MCP 协议的 **MCP Client / Host** 均可通过统一接口即插即用：

```
┌────────────────────┐   ┌────────────────────┐   ┌────────────────────┐
│  Spring AI Client  │   │ Cursor IDE Client  │   │ Claude Desktop Host│
└─────────┬──────────┘   └─────────┬──────────┘   └─────────┬──────────┘
          │                        │                        │
          └────────────────────────┼────────────────────────┘
                                   │
                    【MCP JSON-RPC 2.0 标准总线】
                                   │
          ┌────────────────────────┼────────────────────────┐
          │                        │                        │
          ▼                        ▼                        ▼
┌────────────────────┐   ┌────────────────────┐   ┌────────────────────┐
│ SQLite MCP Server  │   │ GitHub MCP Server  │   │ Legal MCP Server   │
│   (Stdio 进程管道) │   │    (SSE 远程微服务) │   │    (SSE 跨网服务)  │
└────────────────────┘   └────────────────────┘   └────────────────────┘
```

整个生态的复杂度由 $N \times M$ 骤降至 $N + M$。数据与工具提供方只需编写一次 MCP Server，即可被全球所有兼容 MCP 的 AI 终端无缝使用。

---

## 2. MCP 核心分层架构与三大参与角色

MCP 采用高度解耦的 **Host - Client - Server** 分层协作模型：

```
┌───────────────────────────────────────────────────────────┐
│                       MCP Host (宿主环境)                  │
│       (例如: 企业 Agent-Admin 平台 / IDE / 终端桌面)       │
│                                                           │
│  ┌──────────────────────┐       ┌──────────────────────┐  │
│  │     MCP Client A     │       │     MCP Client B     │  │
│  │ (与 Server A 维持会话)│       │ (与 Server B 维持会话)│  │
│  └──────────┬───────────┘       └──────────┬───────────┘  │
└─────────────┼──────────────────────────────┼──────────────┘
              │                              │
     Stdio 进程间通信通道             SSE / HTTP 远程通信通道
              │                              │
              ▼                              ▼
┌───────────────────────────┐   ┌───────────────────────────┐
│       MCP Server A        │   │       MCP Server B        │
│   (本地 SQLite/日志监控器) │   │   (远程内网合同审查微服务) │
└───────────────────────────┘   └───────────────────────────┘
```

### 2.1 三大角色的职责边界

| 架构角色 | 典型载体 | 核心职责 |
| :--- | :--- | :--- |
| **MCP Host** | `agent-admin` 智能体系统、Cursor、Claude Desktop | 负责整个 AI 应用的生命周期管理，调度大模型（LLM），统筹用户界面交互，管理各个 MCP Client 实例的创建与权限审批。 |
| **MCP Client** | `McpSyncClient` / `McpAsyncClient` 协议栈 | 维持与特定 MCP Server 的 1:1 独立双向通信信道，负责底层协议协商、报文序列化/反序列化及错误重试。 |
| **MCP Server** | 独立的本地控制台程序、后台微服务进程 | 边界防线与能力提供者。封装具体的物理系统，通过标准原语暴露可读数据、提示词模板及可执行函数，不直接与大模型对话。 |

---

## 3. MCP 三大核心原语 (Core Primitives) 深度解构

MCP 协议将现实世界的能力标准化抽象为三大基础原语：**Resources（资源）**、**Prompts（提示词）**与**Tools（工具）**。

```
                          ┌────────────────────────┐
                          │   MCP 协议三大核心原语  │
                          └───────────┬────────────┘
                                      │
         ┌────────────────────────────┼────────────────────────────┐
         ▼                            ▼                            ▼
┌──────────────────┐         ┌──────────────────┐         ┌──────────────────┐
│  1. Resources    │         │   2. Prompts     │         │    3. Tools      │
│    (只读上下文)   │         │  (可参数化模板)  │         │  (副作用执行动作)│
├──────────────────┤         ├──────────────────┤         ├──────────────────┤
│• 静态文件 / 文档  │         │• 业务专家预设指令│         │• 函数 / API 动作 │
│• 数据库元数据    │         │• Few-Shot 示例   │         │• 产生物理状态变更│
│• 遵循 URI 寻址    │         │• 动态参数插值    │         │• 严格 JSON Schema│
└──────────────────┘         └──────────────────┘         └──────────────────┘
```

### 3.1 Resources (资源原语)
* **概念定位**：只读的数据源。供 Client 读取并直接灌注给大模型的背景上下文（类似于 RAG 的数据源暴露）。
* **寻址标准**：强制采用标准化 **URI（Uniform Resource Identifier）**。
  - 静态 URI 示例：`file:///workspace/logs/app.log`、`postgres://cluster/orders/schema`。
  - 动态模板（URI Template）示例：`sqlite://tables/{tableName}`、`git://commit/{hash}`。
* **协议交互规范**：
  - `resources/list`：查询当前 Server 支持的所有静态只读资源。
  - `resources/templates/list`：查询支持的动态 URI 模板规则。
  - `resources/read`：依据指定 URI 拉取资源明文（Text）或二进制内容（Blob）。
  - `resources/subscribe`：客户端订阅某资源变动，服务端在其发生变化时通过 `notifications/resources/updated` 推送变更通知。

### 3.2 Prompts (提示词模板原语)
* **概念定位**：服务端封装的领域最佳实践提示词模板。
* **业务价值**：不同的数据源或业务系统最清楚“如何指导大模型与自身协同”。例如，Git MCP Server 预置了 `generate-commit-message` 模板；PostgreSQL MCP Server 预置了 `analyze-slow-query` 模板。
* **协议交互规范**：
  - `prompts/list`：查询当前 Server 提供的所有预制提示词模板及其参数规范。
  - `prompts/get`：传入参数动态解析模板，返回标准的消息列表（包含 `user` 或 `assistant` 角色文本）。

### 3.3 Tools (工具可执行原语)
* **概念定位**：允许大模型调用的可执行动作，通常伴随对物理世界的**状态变更或复杂运算（副作用）**。
* **参数规范**：严格遵循 **JSON Schema 规范** 定义入参签名。
* **协议交互规范**：
  - `tools/list`：向 Client 报告所有可用工具的名称（`name`）、描述（`description`）与入参结构（`inputSchema`）。
  - `tools/call`：接收 Client 发送的结构化参数，执行底层逻辑并返回执行结果数组（可包含文本、图像或嵌入资源），支持通过 `isError: true` 标记受控业务异常。

---

## 4. MCP 通信层机制与协议握手生命周期

MCP 建立在标准的 **JSON-RPC 2.0** 报文规范之上。所有交互均为异步结构化消息。

### 4.1 两种核心传输层（Transport Protocols）对比

```
[ Stdio 传输层 (本地高效隔离) ]
Host (父进程)  ─── stdin 管道 ───>  Server (子进程)
Host (父进程)  <── stdout 管道 ───  Server (子进程)

[ SSE 传输层 (远程微服务与跨网) ]
Host (Client)  ─── HTTP POST /messages ───>  Server (远程应用)
Host (Client)  <── HTTP GET /sse (长流) ────  Server (远程应用)
```

| 维度对比 | Stdio Transport（标准输入输出） | SSE Transport（Server-Sent Events） |
| :--- | :--- | :--- |
| **通信机制** | Host 拉起 Server 子进程，通过管道直接通信。 | 基于标准 HTTP 协议，GET 建立 SSE 下行，POST 发送上行。 |
| **网络开销** | 纯本地进程间 IPC，零网络序列化开销，纳秒级响应。 | 走 TCP/HTTP 网络通信，存在网络延迟与序列化损耗。 |
| **部署拓扑** | 必须运行在同一物理机或容器宿主机内。 | 支持跨物理机、跨机房、内网网关穿透与分布式云部署。 |
| **安全隔离** | 操作系统级进程隔离（低权限账号运行）。 | 依赖标准的 TLS/HTTPS、OAuth2 及网络防火墙。 |
| **典型应用** | 本地 CLI 工具、SQLite、本地文件操作、IDE 扩展。 | 跨系统 ERP 集成、远程私有云知识库、SaaS 接口。 |

---

### 4.2 协议会话生命周期与能力协商（Handshake Protocol）

任何 MCP 连接建立时，都必须经过严格的三步握手协商：

```
Client                                                   Server
  │                                                        │
  │─── 1. initialize 请求 (protocolVersion, capabilities) ──>│
  │                                                        │
  │<── 2. initialize 响应 (capabilities, serverInfo) ───────│
  │                                                        │
  │─── 3. notifications/initialized (就绪确认通知) ────────>│
  │                                                        │
  │              【进入正式服务阶段 (Operation)】            │
  │─── tools/list, resources/read, tools/call ... ────────>│
```

#### 报文交互追踪实例

**第一步：客户端发起能力协商请求 (`initialize`)**
```json
{
  "jsonrpc": "2.0",
  "id": 1,
  "method": "initialize",
  "params": {
    "protocolVersion": "2024-11-05",
    "capabilities": {
      "roots": { "listChanged": true },
      "sampling": {}
    },
    "clientInfo": {
      "name": "agent-admin-backend",
      "version": "1.0.0"
    }
  }
}
```

**第二步：服务端确认并交涉自身支持的能力清单**
```json
{
  "jsonrpc": "2.0",
  "id": 1,
  "result": {
    "protocolVersion": "2024-11-05",
    "capabilities": {
      "tools": { "listChanged": true },
      "resources": { "subscribe": true },
      "prompts": {}
    },
    "serverInfo": {
      "name": "enterprise-legal-mcp",
      "version": "2.1.0"
    }
  }
}
```

**第三步：客户端发送完成确认通知 (`notifications/initialized`)**
```json
{
  "jsonrpc": "2.0",
  "method": "notifications/initialized"
}
```
握手完成后，信道正式就绪，客户端即可发起工具枚举（`tools/list`）或资源查询。

---

## 5. 生产级案例一：企业级本地审计与 SQLite MCP Server（Stdio 模式）

该案例演示如何构建一个独立的本地系统 MCP Server：对外暴露只读日志资源（Resources）、SQLite 表结构查询工具（Tools）及排错提示词（Prompts）。

### 5.1 服务端架构设计与代码实现 (Python SDK 实现)

借助官方 Python MCP SDK（`mcp[cli]`），Server 运行于宿主进程的标准输入输出（Stdio）环境中：

```python
import sqlite3
import os
from mcp.server.fastmcp import FastMCP

# 1. 创建基于 Stdio 的 FastMCP Server 实例
mcp = FastMCP("sqlite-audit-server")

DB_PATH = os.path.expanduser("~/data/audit_sample.db")

def init_db():
    conn = sqlite3.connect(DB_PATH)
    cursor = conn.cursor()
    cursor.execute("""
        CREATE TABLE IF NOT EXISTS system_audit_logs (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            operator VARCHAR(64),
            action VARCHAR(128),
            status VARCHAR(32),
            timestamp DATETIME DEFAULT CURRENT_TIMESTAMP
        )
    """)
    conn.commit()
    conn.close()

init_db()

# ----------------- 1. 原语暴露：Tools (只读查询工具) -----------------
@mcp.tool(description="执行只读 SQL 查询，分析数据库中的审计日志记录。禁止执行 INSERT/UPDATE/DELETE。")
def query_audit_logs(sql: str) -> str:
    # 严格进行只读安全校验
    clean_sql = sql.strip().lower()
    if not clean_sql.startswith("select"):
        return "【安全拦截】：当前工具仅允许 SELECT 只读分析语句。"
    
    conn = sqlite3.connect(DB_PATH)
    cursor = conn.cursor()
    try:
        cursor.execute(sql)
        rows = cursor.fetchall()
        return str(rows)
    except Exception as e:
        return f"SQL执行异常: {str(e)}"
    finally:
        conn.close()

# ----------------- 2. 原语暴露：Resources (只读上下文) -----------------
@mcp.resource("sqlite://schema/{table_name}")
def get_table_schema(table_name: str) -> str:
    """提供指定表的 DDL 表结构只读信息"""
    conn = sqlite3.connect(DB_PATH)
    cursor = conn.cursor()
    cursor.execute(f"SELECT sql FROM sqlite_master WHERE type='table' AND name=?", (table_name,))
    row = cursor.fetchone()
    conn.close()
    return row[0] if row else "未找到对应表结构"

# ----------------- 3. 原语暴露：Prompts (专家分析模板) -----------------
@mcp.prompt(name="audit_anomaly_diagnosis")
def audit_anomaly_diagnosis_prompt(time_range: str) -> str:
    """自动生成用于排查审计日志异常的专家提示词"""
    return f"""
你是一名资深企业网络安全审计专家。
请调用 query_audit_logs 工具检查 {time_range} 时间范围内的审计记录。
重点分析：
1. 是否存在单个 operator 在 1 分钟内失败超过 5 次的操作。
2. 是否存在高危 action（如 DROP、EXPORT、PASSWORD_CHANGE）。
若发现异常，请按【风险等级】【涉事账号】【关联行为】整理为预警清单。
"""

if __name__ == "__main__":
    # 启动 stdio 通信模式
    mcp.run(transport="stdio")
```

---

### 5.2 客户端配置（Host 配置挂载）

在支持 MCP 的客户端（如 Claude Desktop 或我们的 Agent 后端配置）中，通过 `mcpServers` 声明该本地进程：

```json
{
  "mcpServers": {
    "local-audit-service": {
      "command": "python",
      "args": ["/opt/mcp/sqlite_audit_server.py"],
      "env": {
        "PYTHONUNBUFFERED": "1"
      }
    }
  }
}
```
当 Host 启动时，它自动派生该 Python 子进程，通过 stdin 写入 `{"method": "initialize", ...}` 报文，并解析该 Server 暴露的 `query_audit_logs` 工具与 `sqlite://schema` 资源。

---

## 6. 生产级案例二：企业远程法务与知识微服务（SSE 模式）

该案例结合本项目中的实际业务场景，将法务模板与合规名词服务暴露为一个具备网络路由能力的 **Remote MCP Server (SSE 模式)**。

### 6.1 服务端业务逻辑实现

在 Spring 生态中，通过声明标准的注解即可将服务暴露为 MCP 端点：

```java
package com.szb.agent.admin.tool;

import org.springaicommunity.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

/**
 * 企业法律文书与合规工具 MCP 服务
 */
@Component
public class LegalMcpService {

    @McpTool(description = "根据模板名称查询标准的法律文书模板，支持: '劳动合同', '房屋租赁合同', '借款协议'")
    public String queryLegalTemplate(String templateName) {
        if (templateName == null || templateName.isBlank()) {
            return "文书模板名称不能为空";
        }
        if (templateName.contains("劳动")) {
            return """
                   【标准劳动合同规范文本】
                   甲方（用人单位）：__________________
                   乙方（劳动者）：__________________
                   第一条 合同期限：固定期限劳动合同，自生效之日起计算。
                   第二条 劳动报酬：每月按时以银行转账形式足额发放。
                   第三条 双方严格遵照《中华人民共和国劳动合同法》履行。
                   """;
        } else if (templateName.contains("租赁") || templateName.contains("租房")) {
            return """
                   【标准房屋租赁合同规范文本】
                   出租方（甲方）：__________________
                   承租方（乙方）：__________________
                   第一条 房屋坐落地址及室内附属设施详见清单。
                   第二条 租金标准为每月固定金额，押一付三。
                   """;
        }
        return "暂无收录该文书模板: " + templateName;
    }

    @McpTool(description = "查询法律合规学术专有名词定义，支持: 'LPR', 'N加1', '经济补偿金'")
    public String getLegalDefinition(String term) {
        if (term == null || term.isBlank()) {
            return "查询专有名词不能为空";
        }
        if (term.toUpperCase().contains("LPR")) {
            return "【LPR（贷款市场报价利率）】由中国人民银行授权全国银行间同业拆借中心计算发布。民间借贷利率上限为合同成立时一年期LPR的4倍。";
        } else if (term.contains("N加1") || term.contains("N+1")) {
            return "【N+1 补偿机制】用人单位在特定合法解除劳动合同时未提前30天书面通知的，需额外发放一个月工资作为代通知金。";
        }
        return "未查询到词条 '" + term + "' 的标准释义。";
    }
}
```

---

### 6.2 SSE 模式的端到端调用流

当服务端启动 WebFlux SSE 传输模式时，整个网络调用流如下：

```
MCP Client (Spring AI)                               MCP Server (WebFlux)
     │                                                        │
     │ 1. HTTP GET /mcp/sse (建立长连接下行通道)                │
     │───────────────────────────────────────────────────────>│
     │<── 2. event: endpoint, data: /mcp/message?id=sess_001 ──│
     │                                                        │
     │ 3. HTTP POST /mcp/message?id=sess_001 (发送 JSON-RPC)   │
     │    Body: {"method":"tools/call","params":{...}}        │
     │───────────────────────────────────────────────────────>│
     │                                                        │
     │<── 4. (经由 SSE 下行通道返回执行结果)                     │
     │    data: {"jsonrpc":"2.0","result":{...}}              │
```

---

## 7. 实战案例三：Spring AI 动态路由与智能体角色装配

在企业智能体系统中，不能将所有的 MCP 工具一股脑全量挂载给大模型，必须根据当前对话的**智能体角色（AiChatRole）**实施动态细粒度授权。

### 7.1 角色元数据与客户端的精准过滤

在 `agent-admin` 平台的对话服务中，我们实现了将角色绑定的 `mcpClientNames` 动态转换为 Spring AI 的标准 `ToolCallback` 体系：

```java
package com.szb.agent.admin.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import com.szb.agent.admin.domain.AiChatRole;
import io.modelcontextprotocol.client.McpSyncClient;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class McpToolAssemblyService {

    // 自动装配容器中所有启用的 MCP 同步客户端实例
    @Autowired(required = false)
    private List<McpSyncClient> mcpClients;

    @Autowired(required = false)
    private McpClientCommonProperties mcpClientCommonProperties;

    /**
     * 依据智能体角色权限动态提取并装配 MCP 工具
     */
    public List<ToolCallback> resolveMcpToolsForRole(AiChatRole chatRole) {
        List<ToolCallback> resolvedTools = new ArrayList<>();

        if (CollUtil.isEmpty(mcpClients) || CollUtil.isEmpty(chatRole.getMcpClientNames())) {
            return resolvedTools;
        }

        // 遍历该角色允许访问的所有 MCP Client 名称
        for (String clientName : chatRole.getMcpClientNames()) {
            String targetClientName = mcpClientCommonProperties.getName() + " - " + clientName;

            for (McpSyncClient mcpClient : mcpClients) {
                // 精准匹配当前客户端
                if (ObjUtil.notEqual(mcpClient.getClientInfo().name(), targetClientName)) {
                    continue;
                }

                // 核心适配器：将底层 MCP 工具集自动转换为 Spring AI 统一的 ToolCallback 数组
                SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
                        .mcpClients(mcpClient)
                        .build();

                ToolCallback[] callbacks = provider.getToolCallbacks();
                CollUtil.addAll(resolvedTools, callbacks);
            }
        }
        return resolvedTools;
    }
}
```

---

### 7.2 智能体端到端执行时序图

整个业务闭环从用户提问、意图识别、跨网络 RPC 调度到最终流式输出的完整流程如下：

```mermaid
sequenceDiagram
    autonumber
    actor User as 用户前端
    participant App as AiChatMessageService
    participant LLM as 大语言模型 (ChatModel)
    participant Client as McpSyncClient
    participant Server as LegalMcpServer

    User->>App: 提问: "帮我拟一份劳动合同并说明N+1标准"
    App->>App: resolveMcpToolsForRole() 挂载 legal_mcp 工具集
    App->>LLM: 发送提问 + 可用 Tools 列表
    LLM-->>App: 响应 ToolCall: query_legal_template("劳动合同")
    App->>Client: 派发工具执行请求
    Client->>Server: 发送 JSON-RPC tools/call (HTTP/SSE)
    Server-->>Client: 返回合同文本规范明文
    Client-->>App: 回传 ToolCallback 执行结果
    App->>LLM: 携带 Observation 再次请求模型
    LLM-->>User: 实时流式输出格式化排版的劳动合同与补偿条款解读
```

---

## 8. MCP 生产级安全防护与风险治理

引入 MCP 在打破工具壁垒的同时，也带来了外部代码与网络执行的安全隐患。在企业级投产中必须建立四道安全防线：

### 8.1 最小权限原则与操作分级

```
┌────────────────────────────────────────────────────────┐
│                   MCP 工具调用安全矩阵                  │
├────────────────────┬───────────────────────────────────┤
│ 只读无害操作 (L1)   │ 直接执行 (如查询名词、读取公有日志) │
├────────────────────┼───────────────────────────────────┤
│ 业务变更操作 (L2)   │ 记录审计日志并限流 (如新增数据行) │
├────────────────────┼───────────────────────────────────┤
│ 高危敏感操作 (L3)   │ 必须触发 Human-in-the-Loop 确认    │
│                    │ (如删除数据表、对外转账、发送邮件)│
└────────────────────┴───────────────────────────────────┘
```

对于 L3 级高危动作，MCP Client 必须向前端抛出确认弹窗，要求操作者在界面输入二次确认口令后方可放行。

### 8.2 严格的数据输入校验与防越权
* **SQL 注入防范**：数据库类 MCP Server 必须使用预编译参数（Prepared Statement），严禁执行原始 SQL 拼接。
* **路径穿透拦截（Path Traversal）**：文件类 MCP Server 必须对读取的文件路径进行 `Path.normalize()` 与白名单目录比对，严禁读取 `/etc/passwd` 或跨目录 `../../`。

### 8.3 敏感凭证与隔离治理
* 智能体大模型不应直接接触数据库账号密码或第三方 API Token。
* 凭证统一保管在 MCP Server 端的安全配置中心（如 Vault 或系统环境变量），模型仅持有抽象的工具调用权。

---

## 9. Tool、Skill 与 MCP 的终极协同架构对比

在现代化企业级智能体架构中，**Tool、Skill 与 MCP** 并非互斥关系，而是构成了相互支撑的三层能力矩阵：

```
┌───────────────────────────────────────────────────────────────────────────┐
│                       智能体决策与编排引擎 (LLM Engine)                    │
└─────────────────────────────────────┬─────────────────────────────────────┘
                                      │
          ┌───────────────────────────┼───────────────────────────┐
          ▼                           ▼                           ▼
┌───────────────────┐       ┌───────────────────┐       ┌───────────────────┐
│  1. 静态 @Tool    │       │   2. 动态 Skill   │       │   3. 开放 MCP     │
│   (代码级原子组件) │       │   (业务级 SOP 包) │       │   (协议级连接总线)│
├───────────────────┤       ├───────────────────┤       ├───────────────────┤
│• 宿主工程内部硬编码│       │• 存入数据库       │       │• 独立子进程/微服务│
│• 执行简单计算     │       │• 约束大模型业务   │       │• 跨语言/跨机器标准│
│• 需重启服务生效   │       │  推理与输出标准   │       │• 支持只读资源与   │
│• 粒度：函数原子级 │       │• 粒度：业务流程级 │       │  双向提示词模板   │
└───────────────────┘       └───────────────────┘       └───────────────────┘
```

### 三者核心维度全景对比

| 核心维度 | 静态工具 (@Tool) | 智能体技能 (Skill) | 模型上下文协议 (MCP) |
| :--- | :--- | :--- | :--- |
| **标准化程度** | 框架私有（如 Spring AI / LangChain 特有） | 格式标准（如 `SKILL.md` 规范） | **行业公开标准（Anthropic 联合开源协议）** |
| **能力承载** | 单一函数方法（Method） | 业务流程 SOP + 执行脚本 + 规约模板 | **三大完整原语：Resources + Prompts + Tools** |
| **解耦与生态** | 无解耦，与项目代码强绑定 | 数据库存储，支持运行时热插拔 | **极度解耦**，跨语言、跨机器、即插即用生态 |
| **典型适用场景**| 计算贷款利息、获取当前系统时间 | 会议纪要生成规约、代码审查五步法 | 连接本地 SQLite、访问内网 GitLab、对接 CRM 系统 |

通过构建 **“以静态 Tool 处理轻量原子逻辑，以 Skill 固化企业核心 SOP，以 MCP 统领海量外部数据与系统总线”** 的三位一体架构，企业级智能体方能在复杂多变的业务场景中兼顾安全性、灵活性与扩展性。
