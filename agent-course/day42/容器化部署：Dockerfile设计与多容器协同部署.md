# 容器化部署：Dockerfile设计与多容器协同部署 (含 Prometheus + Grafana + Agent 实战)

在上节课 [Day 42 分布式链路监控](file:///Users/mj/ideaProjects/agent-parent/agent-admin/course/day42/%E5%88%86%E5%B8%83%E5%BC%8F%E9%93%BE%E8%B7%AF%E7%9B%91%E6%8E%A7%EF%BC%9A%E4%BD%BF%E7%94%A8Micrometer%E8%BF%9B%E8%A1%8C%E6%80%A7%E8%83%BD%E5%9F%8B%E7%82%B9%E4%B8%8E%E6%97%A5%E5%BF%97%E8%BF%BD%E8%B8%AA.md) 中，我们学习了如何通过 Micrometer 进行性能埋点并暴露 `/actuator/prometheus` 端点。在实际生产环境中，**必须部署 Prometheus（指标采集器）与 Grafana（大盘可视化）** 才能将这些观测指标转化为可视化面板与实时告警。

本节课我们将落脚于**容器化生产部署实战**，详细讲解如何编写符合 Java 17 / Spring Boot 3 规范的 Dockerfile，配置 Prometheus 采集目标，并通过 `docker-compose.yml` 实现 Agent 后端、Qdrant 向量库、MySQL、Redis 以及 Prometheus + Grafana 监控组件的一键协同部署。

---

## 1. 生产环境多容器协同架构图

```
                        ┌──────────────────────────────────────────────┐
                        │             用户/浏览器 / API 网关            │
                        └──────────────────────┬───────────────────────┘
                                               │
                           ┌───────────────────┴───────────────────┐
                           ▼                                       ▼
                 [ Grafana 可视化大盘 ]                  [ agent-admin 后端 ]
                   (Port: 3000)                           (Port: 8080)
                           │                                       │
                           │ (查询 PromQL)                         │ (暴露 /actuator/prometheus)
                           ▼                                       │
                 [ Prometheus 采集器 ] ◄───────────────────────────┘
                   (Port: 9090) (15s 周期 Pull 抓取)
                                                                   │
                                           ┌───────────────────────┼───────────────────────┐
                                           ▼                       ▼                       ▼
                                   [ Qdrant 向量库 ]          [ MySQL 数据库 ]         [ Redis 缓存 ]
                                   (Port: 6333/6334)         (Port: 3306)            (Port: 6379)
```

---

## 2. Java 17 / Spring Boot 3 规范 Dockerfile 设计

生产环境的 Dockerfile 需要保证**最小化镜像体积、固定 JDK 17 运行环境与合理的 JVM 堆内存参数**。

### 2.1 优化后的 Dockerfile (`agent-admin/Dockerfile`)

```dockerfile
# 1. 基础镜像：使用 JRE 17 瘦身版
FROM eclipse-temurin:17-jre-alpine

# 替换 Alpine 为国内阿里云镜像源加速，并预装 Python3 与 Node.js/npm 环境（支持动态技能与 Stdio MCP 运行）
RUN sed -i 's/dl-cdn.alpinelinux.org/mirrors.aliyun.com/g' /etc/apk/repositories && \
    apk add --no-cache python3 nodejs npm && \
    npm config set registry https://registry.npmmirror.com

# 2. 设置工作目录
RUN mkdir -p /app
WORKDIR /app

# 3. 复制编译打包后的 jar 包
COPY target/agent-admin.jar app.jar

# 4. 设置环境变量 (时区 Asia/Shanghai + JVM 参数限制)
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms512m -Xmx1024m -XX:+UseG1GC -Dfile.encoding=UTF-8 -Djava.security.egd=file:/dev/./urandom"

# 5. 暴露端口
EXPOSE 8080

# 6. 容器健康检查
HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
  CMD wget --quiet --starts-with-no-proxy --spider http://localhost:8080/actuator/health || exit 1

# 7. 启动命令
ENTRYPOINT ["sh", "-c", "java ${JAVA_OPTS} -jar app.jar"]
```

---

## 3. 配置 Prometheus 采集脚本 (`prometheus.yml`)

Prometheus 需要通过配置文件，定期向 `agent-admin` 服务的 `/actuator/prometheus` 端口发起 Pull 抓取：

```yaml
global:
  scrape_interval: 15s     # 抓取周期：15 秒
  evaluation_interval: 15s # 告警规则评估周期：15 秒

scrape_configs:
  - job_name: 'prometheus'
    static_configs:
      - targets: ['localhost:9090']

  # 🛡️ 抓取 Agent 后端应用指标
  - job_name: 'agent-admin-app'
    metrics_path: '/actuator/prometheus'
    scrape_interval: 10s
    static_configs:
      - targets: ['agent-admin:8080'] # 映射 Docker 网络中的服务名
```

---

## 4. 多容器协同编排 (`docker-compose.yml`)

通过 `docker-compose.yml` 可以一键串联所有依赖服务，构建隔离的 Docker 内部网络（`agent-network`）：

```yaml
version: '3.8'

networks:
  agent-network:
    driver: bridge

volumes:
  mysql_data:
  redis_data:
  qdrant_data:
  prometheus_data:
  grafana_data:

services:
  # 1. 🛡️ Agent 后端服务
  agent-admin:
    build:
      context: .
      dockerfile: Dockerfile
    container_name: agent-admin
    restart: always
    environment:
      - SPRING_PROFILES_ACTIVE=prod
      - SPRING_DATASOURCE_URL=jdbc:mysql://mysql:3306/agent_admin?useUnicode=true&characterEncoding=utf8&useSSL=false
      - SPRING_DATA_REDIS_HOST=redis
      - SPRING_AI_VECTORSTORE_QDRANT_HOST=qdrant
    ports:
      - "8080:8080"
    networks:
      - agent-network
    depends_on:
      - mysql
      - redis
      - qdrant

  # 2. 📊 Prometheus 性能指标采集器
  prometheus:
    image: prom/prometheus:latest
    container_name: prometheus
    restart: always
    volumes:
      - ./prometheus.yml:/etc/prometheus/prometheus.yml
      - prometheus_data:/prometheus
    command:
      - '--config.file=/etc/prometheus/prometheus.yml'
      - '--storage.tsdb.path=/prometheus'
    ports:
      - "9090:9090"
    networks:
      - agent-network

  # 3. 📈 Grafana 可视化大盘面板
  grafana:
    image: grafana/grafana:latest
    container_name: grafana
    restart: always
    ports:
      - "3000:3000"
    environment:
      - GF_SECURITY_ADMIN_PASSWORD=admin
    volumes:
      - grafana_data:/var/lib/grafana
    networks:
      - agent-network
    depends_on:
      - prometheus

  # 4. 🔍 Qdrant 向量数据库
  qdrant:
    image: qdrant/qdrant:v1.13.0
    container_name: qdrant
    restart: always
    ports:
      - "6333:6333"
      - "6334:6334"
    volumes:
      - qdrant_data:/qdrant/storage
    networks:
      - agent-network

  # 5. 🗄️ MySQL 8.0 数据库
  mysql:
    image: mysql:8.0
    container_name: mysql
    restart: always
    environment:
      - MYSQL_ROOT_PASSWORD=root
      - MYSQL_DATABASE=agent_admin
    ports:
      - "3306:3306"
    volumes:
      - mysql_data:/var/lib/mysql
    networks:
      - agent-network

  # 6. 🚀 Redis 缓存
  redis:
    image: redis:alpine
    container_name: redis
    restart: always
    ports:
      - "6379:6379"
      - redis_data:/data
    networks:
      - agent-network
```

---

## 5. Grafana 数据源与 AI Agent 仪表盘大盘配置

### 5.1 配置 Prometheus 数据源
1. 浏览器打开 `http://localhost:3000`，使用默认账号密码 `admin / admin` 登录 Grafana。
2. 依次点击 **Connections ➔ Data Sources ➔ Add data source**。
3. 选择 **Prometheus**，在 URL 填入 `http://prometheus:9090`（利用 Docker 内部网络直接通信），点击 **Save & test** 出现绿字提示说明成功。

### 5.2 核心面板（PromQL）查询语句参考

要在 Grafana 中可视化智能体指标，可直接添加以下 Panel：

1. **LLM 响应延迟 P95 分布 (秒)**：
   ```promql
   histogram_quantile(0.95, sum(rate(http_server_requests_seconds_bucket{uri=~".*chat.*"}[5m])) by (le))
   ```
2. **AI Agent 每秒 Token 吞吐速率**：
   ```promql
   sum(rate(gen_ai_tokens_total[1m]))
   ```
3. **Skill 动态技能执行失败率 (%)**：
   ```promql
   (sum(rate(agent_skill_execution_seconds_count{outcome="ERROR"}[5m])) / sum(rate(agent_skill_execution_seconds_count[5m]))) * 100
   ```

---

## 6. 一键部署指令与运维命令

在项目根目录下，执行以下命令即可启动全套容器：

```bash
# 1. 编译打成 Jar 包
mvn clean package -DskipTests

# 2. 一键构建并启动多容器服务
docker-compose up -d --build

# 3. 查看应用容器的实时运行日志
docker-compose logs -f agent-admin

# 4. 查看多容器运行状态与内存占用
docker-compose ps
docker stats
```

---

## 7. 课堂练习

### 7.1 思考题
1. 为什么在 `docker-compose.yml` 中，Grafana 连接 Prometheus 的 URL 填的是 `http://prometheus:9090` 而不是 `http://localhost:9090`？
2. 在 Dockerfile 中，使用 `HEALTHCHECK` 探针对容器的高可用自动自愈有什么重要意义？

---

### 7.2 实践部署题
在本地运行 `docker-compose up -d` 命令起起全套服务，访问 `http://localhost:3000` 配置 Prometheus 数据源，截图记录导入面板后抓取的 `jvm_memory_used_bytes`（JVM 内存占用）指标图表。
