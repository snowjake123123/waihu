# 使用nginx作为基础镜像
FROM jiufire-acr-registry.cn-hangzhou.cr.aliyuncs.com/jiufire/basic/nginx:latest

# 复制构建好的dist目录到nginx目录
COPY dist/ /usr/share/nginx/html/

# 复制nginx配置文件
COPY nginx.conf /etc/nginx/nginx.conf

# 暴露80端口
EXPOSE 80

# 启动nginx
CMD ["nginx", "-g", "daemon off;"]
