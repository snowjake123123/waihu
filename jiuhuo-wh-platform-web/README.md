# 久火云呼 · 前端

久火云呼的前端应用，一个入口两套界面：

- **工作台端** `/workbench/*`：坐席工作台、外呼任务、通话记录、电话授权、管理看板、AI 分析与问题库、研发需求池、外呼日小结、系统配置
- **管理端** `/admin/*`：平台概览、云账号、应用与坐席、计费规则、用量流水、账单

## 技术栈

Vue 3.2 + Element Plus 2.1 + Vue Router 4 + Axios + ECharts + Vite 2

## 与 ERP 的关系

| 维度 | 方案 |
|---|---|
| 登录 | **共用 ERP 账号**，没有独立登录入口。从 ERP 顶栏的「久火云呼」图标点进来时把 token 带过来，前端存进 localStorage |
| 后端 | 独立服务 `jiuhuo-wh-platform`（默认 9997），请求统一走 `/api` 前缀，`Authorization: Bearer {token}` |
| 数据库 | 与 ERP 完全独立，前端无需感知 |

## 本地启动

```bash
npm install --registry=https://registry.npmmirror.com
npm run dev          # http://localhost:8083
```

开发服务器已配置代理：`/api` → `http://localhost:9997`。

## 进入方式

1. ERP 顶栏「久火云呼」图标 → 自动打开 `http://localhost:8083/workbench/home?token=<token>`
2. 令牌失效时提示「登录状态已失效，请从 ERP 顶栏的「久火云呼」入口重新进入」
3. 平台内右上角「返回 ERP」可回到 ERP 系统

## 构建

```bash
npm run build        # 产物在 dist/
```

部署时把 `dist/` 交给 Nginx，`/api` 反向代理到外呼平台后端；ERP 侧 `entry.vue` 的平台地址通过 `VITE_WH_PLATFORM_URL` 或直接修改常量指向正式域名。

## 目录结构

```
src
├── api/wh/                工作台端与管理端接口封装
├── layout/index.vue       双端布局（顶栏切换 + 左侧菜单）
├── router/index.js        路由与令牌注入
├── utils/auth.js          令牌存取与 ERP 入口地址
├── utils/request.js       axios 封装（统一错误提示与 401 处理）
├── views/workbench/       11 个工作台端页面 + wh-ui.scss
├── views/admin/           6 个管理端页面
└── views/login.vue        无令牌时的引导页
```
