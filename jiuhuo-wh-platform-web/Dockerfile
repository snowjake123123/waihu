# 外呼工作台前端镜像：Node 构建 + Nginx 托管（history 回退 / /api 反代 / assets 强缓存）
FROM node:18-alpine AS build
WORKDIR /app

# 依赖层单独缓存：package 文件不变时复用 npm ci 结果
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY . .
ARG VITE_API_BASE_URL=/api
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}
RUN npm run build

FROM nginx:1.25-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
