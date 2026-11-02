#!/usr/bin/env bash
set -e

# =====================================================================
# agent-admin Docker 自动化部署脚本
# =====================================================================

IMAGE_NAME="agent-admin"
TAG="1.0.0"
CONTAINER_NAME="agent-admin"
PORT="8080"
PROFILE="prod"

echo "=========================================="
echo " 开始部署服务: ${CONTAINER_NAME} (${PROFILE} 环境)"
echo "=========================================="

# 1. 停止并删除已存在的同名容器
if [ "$(docker ps -aq -f name=^/${CONTAINER_NAME}$)" ]; then
    echo "--> [2/5] 检测到已存在容器 ${CONTAINER_NAME}，停止并清理中..."
    docker stop "${CONTAINER_NAME}" || true
    docker rm "${CONTAINER_NAME}" || true
fi

# 2. 删除同名的旧镜像
if [ "$(docker images -q ${IMAGE_NAME}:${TAG})" ]; then
    echo "--> [3/5] 清理同名旧镜像 ${IMAGE_NAME}:${TAG}..."
    docker rmi "${IMAGE_NAME}:${TAG}" || true
fi

# 3. 构建新的 Docker 镜像
echo "--> [4/5] 开始构建 Docker 镜像 ${IMAGE_NAME}:${TAG}..."
docker build -t "${IMAGE_NAME}:${TAG}" .

# 5. 启动新的 Docker 容器
echo "--> [5/5] 启动新的容器 ${CONTAINER_NAME}..."
docker run -d \
  --name "${CONTAINER_NAME}" \
  -p "${PORT}:${PORT}" \
  -e SPRING_PROFILES_ACTIVE="${PROFILE}" \
  --restart=always \
  "${IMAGE_NAME}:${TAG}"

echo "=========================================="
echo " 🎉 部署完成！"
echo " 容器名称: ${CONTAINER_NAME}"
echo " 运行端口: ${PORT}"
echo " 运行环境: ${PROFILE}"
echo " 查看日志: docker logs -f ${CONTAINER_NAME}"
echo "=========================================="
