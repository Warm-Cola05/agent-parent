# 使用轻量级 Nginx 镜像
FROM nginx:alpine

# 拷贝完整的 Nginx 配置文件覆盖 /etc/nginx/nginx.conf
COPY nginx.conf /etc/nginx/nginx.conf

# 拷贝打包好的 dist 目录静态资源至 Nginx 目录
COPY dist /usr/share/nginx/html

# 暴露前端 Web 80 端口
EXPOSE 80

# 启动 Nginx
CMD ["nginx", "-g", "daemon off;"]
