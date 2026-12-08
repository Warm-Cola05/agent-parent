# agent-parent

基于 **Spring Boot 3 + Spring AI + LangChain4j + Vue 3** 的企业级 AI 智能体（Agent）平台，覆盖模型接入、智能对话、知识库、MCP 工具、技能、工作流编排与监控等能力。

## 项目结构

```text
agent-parent/
├── agent-admin/            # 后端服务（Spring Boot 3 + Spring AI Alibaba）
├── agent-web/              # 前端管理台（Vue 3 + Element Plus + Pinia + Vite）
├── agent-course/           # 学习笔记与课程资料（Spring AI / LangChain4j / RAG / MCP 等）
└── skills/                 # 内置技能定义（Markdown）
```

## 核心功能

- **AI 对话与会话管理**：支持多模型对话、会话历史记录与消息管理，提供 AI 助手大屏。
- **模型管理**：接入 DashScope、DeepSeek、OpenAI、Ollama、智谱 AI 等模型平台。
- **智能体能力**：角色（Role）、技能（Skill）、工具（Tool）、MCP Client / Server 管理。
- **知识库与 RAG**：文档入库、分段与向量检索，支持 Qdrant 向量数据库。
- **工作流设计**：可视化工作流设计与运行监控。
- **系统管理**：用户与登录认证（JWT + Spring Security）、文件存储（MinIO）等。

## 技术栈

**后端**

- Java 17、Spring Boot 3.5、Spring Security
- Spring AI 1.1.7、Spring AI Alibaba（DashScope）
- LangChain4j、MCP Client / Server
- MyBatis-Plus、MySQL、Redis、MinIO、Qdrant
- Spring AI Tika Document Reader（文档解析）、Micrometer + Prometheus（监控）

**前端**

- Vue 3 + TypeScript + Vite
- Element Plus、Pinia、Vue Router
- Axios、Marked

## 本地启动

### 后端

1. 准备 MySQL、Redis，以及可选的 MinIO / Qdrant。
2. 修改 `agent-admin/src/main/resources/application-dev.yaml` 中的数据库、Redis、模型 API Key 等配置（仓库中均为占位符）。
3. 运行 `AgentAdminApplication`，默认端口 `8080`。

### 前端

```bash
cd agent-web
npm install
npm run dev
```

## 说明

- 仓库中的配置文件均为本地开发占位示例，请使用自己的 API Key 与环境地址。
- `agent-course/` 为个人学习笔记，仅供学习参考。
