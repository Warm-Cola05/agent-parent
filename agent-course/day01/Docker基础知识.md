# Docker 基础知识与常用命令

在现代 Agent 项目开发中，大模型及应用本身往往需要配合多种中间件共同工作（例如 MySQL 关系型数据库、Redis 缓存、Qdrant 向量数据库等）。为了避免繁琐的本地环境安装、版本冲突以及“在我的电脑上能跑，在你的电脑上跑不起来”的尴尬，我们使用 **Docker** 进行快速部署。

本节课的核心目标是：**掌握 Docker 的核心概念与常用指令，为后续微服务与中间件的集成打下坚实基础**。

---

## 1. 什么是 Docker？

### 1.1 容器与虚拟机

传统虚拟机（如 VMware、VirtualBox）会虚拟出一整套完整的硬件和独立的操作系统，其启动慢、占用内存高（数 GB 起步）。 而 **Docker 容器** 是应用层面的隔离：它直接复用宿主机的操作系统内核，只打包应用运行所必须的代码、库文件和配置。这使得容器体积超轻量（通常几十 MB）、启动极其迅速（秒级）。

### 1.2 Docker 的三大核心概念

1. **镜像 (Image)**：一个只读的模板，包含了运行某个软件所需的所有内容（代码、运行环境、系统库等）。类似于面向对象编程中的“类”。
2. **容器 (Container)**：由镜像启动运行的实例。每个容器都是一个相互隔离的安全沙箱。类似于类实例化出的“对象”。
3. **仓库 (Registry)**：集中存放镜像的地方（如 Docker Hub、阿里云镜像服务），可以从中拉取（Pull）或推送（Push）镜像。

---

## 2. Docker 安装与配置

请根据你的操作系统安装 **Docker Desktop**：

- **Mac / Windows**：直接前往 [Docker 官网](https://www.docker.com/products/docker-desktop/) 下载并运行图形化安装包。
- **Linux (Ubuntu)**：

  ```bash
  sudo apt-get update
  sudo apt-get install docker-ce docker-ce-cli containerd.io
  ```

安装完成后，打开命令行执行以下命令检查是否安装成功：

```bash
docker version
```

---

## 3. Docker 常用命令速查

### 3.1 镜像管理命令

- **拉取镜像**：从仓库下载镜像到本地

  ```bash
  docker pull <镜像名>:<版本号>
  # 示例：拉取 redis 最新版本
  docker pull redis:alpine
  ```
- **查看本地镜像**：

  ```bash
  docker images
  ```
- **删除本地镜像**：

  ```bash
  docker rmi <镜像ID或镜像名>
  ```

### 3.2 容器生命周期管理

- **创建并运行容器**（最常用）：

  ```bash
  docker run [选项] <镜像名>
  ```

  **常用选项说明**：
  - `-d`：后台运行容器（Daemon 模式）。
  - `-p <宿主机端口>:<容器端口>`：进行端口映射（非常关键！）。
  - `--name <容器名称>`：为容器指定一个容易记的名称。
  - `-e KEY=VALUE`：设置容器内部的环境变量（常用于设置密码、数据库名等）。
  - `-v <宿主机路径>:<容器内路径>`：目录/文件挂载（数据持久化）。
- **查看运行中的容器**：

  ```bash
  docker ps
  ```
- **查看所有容器**（包括已停止的）：

  ```bash
  docker ps -a
  ```
- **启动 / 停止 / 重启容器**：

  ```bash
  docker start <容器名或容器ID>
  docker stop <容器名或容器ID>
  docker restart <容器名或容器ID>
  ```
- **删除已停止的容器**：

  ```bash
  docker rm <容器名或容器ID>
  ```

### 3.3 容器诊断与交互

- **查看容器日志**（排查报错神器）：

  ```bash
  docker logs -f <容器名或容器ID>
  # -f 参数代表实时追踪日志输出
  ```
- **进入容器内部交互**：

  ```bash
  docker exec -it <容器名> /bin/bash (或 /bin/sh)
  # -it 代表以交互式终端模式进入
  ```
- **查看容器详细元数据**：

  ```bash
  docker inspect <容器名或容器ID>
  ```

---

## 4. Docker 网络概念与通信模式

在单机部署多个容器（例如后端 Java 容器与 MySQL 数据库容器）时，容器之间通常需要相互通信。如果仅仅依赖宿主机 IP 或者是默认的 bridge 网络，容器 IP 可能会在重启时发生改变，导致配置失效。

### 4.1 为什么不能用 localhost？

如果你在后端 Java 容器中访问 `localhost:3306` 去连接数据库，连接必定会失败。因为在容器内部，`localhost` 指向的是**当前容器自身的网络栈**，而不是宿主机或其他容器。

### 4.2 Docker 常见网络模式

1. **Bridge 模式（桥接网络，默认）**：Docker 在宿主机上虚拟一个网桥，每个容器连接到该网桥并分配一个私有 IP。
2. **Host 模式（主机网络）**：容器直接共享宿主机的网络命名空间，容器没有独立的 IP，直接占用宿主机的端口。性能最高但容易出现端口冲突。
3. **None 模式**：容器没有网络接口，只有本地回环接口，适用于不需要网络的高安全隔离场景。

### 4.3 自定义 Bridge 网络与 DNS 解析（推荐）

在 Docker 中，如果我们将容器加入**同一个自定义桥接网络**中，Docker 内部自带的 DNS 服务器会允许我们**直接通过“容器名称”来进行通信**，而不再需要关心具体的容器 IP！

#### 核心操作命令：

- **创建自定义网络**：

  ```bash
  docker network create agent-network
  ```
- **查看所有网络列表**：

  ```bash
  docker network ls
  ```
- **将已运行的容器连接到网络**：

  ```bash
  docker network connect agent-network <容器名>
  ```
- **检查网络内部连接的容器详情**：

  ```bash
  docker network inspect agent-network
  ```

---
