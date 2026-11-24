#!/usr/bin/env bash
set -e

# =====================================================================
# agent-web 前端 Docker 自动化部署脚本
# =====================================================================

IMAGE_NAME="agent-web"
TAG="1.0.0"
CONTAINER_NAME="agent-web"
PORT="9000"

echo "=========================================="
echo " 开始部署前端服务: ${CONTAINER_NAME}"
echo "=========================================="

# 1. 检查是否存在 dist 静态文件目录
if [ ! -d "dist" ]; then
    echo "❌ 错误: 未检测到 dist 打包目录，请先执行 npm run build 进行前端构建"
    exit 1
fi

# 2. 停止并删除已存在的同名容器
if [ "$(docker ps -aq -f name=^/${CONTAINER_NAME}$)" ]; then
    echo "--> [1/4] 检测到已存在容器 ${CONTAINER_NAME}，停止并清理中..."
    docker stop "${CONTAINER_NAME}" || true
    docker rm "${CONTAINER_NAME}" || true
fi

# 3. 删除同名的旧镜像
if [ "$(docker images -q ${IMAGE_NAME}:${TAG})" ]; then
    echo "--> [2/4] 清理同名旧镜像 ${IMAGE_NAME}:${TAG}..."
    docker rmi "${IMAGE_NAME}:${TAG}" || true
fi

# 4. 构建新的 Docker 镜像
echo "--> [3/4] 开始构建前端 Docker 镜像 ${IMAGE_NAME}:${TAG}..."
docker build -t "${IMAGE_NAME}:${TAG}" .

# 5. 启动新的 Docker 容器
echo "--> [4/4] 启动新的前端容器 ${CONTAINER_NAME}..."
docker run -d \
  --name "${CONTAINER_NAME}" \
  -p "${PORT}:80" \
  --restart=always \
  "${IMAGE_NAME}:${TAG}"

echo "=========================================="
echo " 🎉 前端部署完成！"
echo " 容器名称: ${CONTAINER_NAME}"
echo " 访问端口: ${PORT}"
echo " 查看日志: docker logs -f ${CONTAINER_NAME}"
echo "=========================================="
