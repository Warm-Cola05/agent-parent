FROM eclipse-temurin:17-jre-alpine

## 替换 Alpine 为国内阿里云镜像源加速，并预装 Python3 与 Node.js/npm 环境（支持动态技能与 Stdio MCP 运行）
RUN sed -i 's/dl-cdn.alpinelinux.org/mirrors.aliyun.com/g' /etc/apk/repositories && \
    apk add --no-cache python3 nodejs npm && \
    npm config set registry https://registry.npmmirror.com

## 创建目录，并使用它作为工作目录
RUN mkdir -p /app
WORKDIR /app

## 将后端项目的 Jar 文件复制到镜像中（支持版本号通配符）
COPY ./agent-admin-*.jar app.jar

## 设置 TZ 时区与 JVM 参数
ENV TZ=Asia/Shanghai JAVA_OPTS="-Xms512m -Xmx1024m -XX:+UseG1GC -Dfile.encoding=UTF-8 -Djava.security.egd=file:/dev/./urandom"

## 暴露后端项目的 8080 端口
EXPOSE 8080

## 启动后端项目，支持通过环境变量 SPRING_PROFILES_ACTIVE 动态切换环境（默认 prod）
CMD java ${JAVA_OPTS} -Dspring.profiles.active=${SPRING_PROFILES_ACTIVE:-prod} -jar app.jar
