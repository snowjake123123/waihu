# 久火云呼 · 前端

久火云呼的前端应用，一个入口两套界面：

- **工作台端** `/workbench/*`：坐席工作台、外呼任务、通话记录、电话授权、管理看板、AI 分析与问题库、研发需求池、外呼日小结、系统配置
- **管理端** `/admin/*`：平台概览、云账号、应用与坐席、计费规则、用量流水、账单

## 技术栈

Vue 3.2 + Element Plus 2.1 + Vue Router 4 + Axios + ECharts + Vite 2

## 与 ERP 的关系

| 维度 | 方案 |
|---|---|
| 登录 | **共用 ERP 账号**，没有独立登录入口。从 ERP 顶栏的「久火云呼」入口进来时只带一次性 `code`，前端用它换发同源 HttpOnly 会话 Cookie（`WH_SESSION`），浏览器不保存 ERP 令牌 |
| 后端 | 独立服务 `jiuhuo-wh-platform`（默认 9997），请求统一走 `/api` 前缀，鉴权靠同源 Cookie（`withCredentials`） |
| 数据库 | 与 ERP 完全独立，前端无需感知 |

## 本地启动

```bash
npm install --registry=https://registry.npmmirror.com
npm run dev          # http://localhost:8083
```

开发服务器已配置代理：`/api` → `http://localhost:9997`。同源代理下不需要跨域；
若前端直连后端地址（`VITE_API_BASE_URL=http://127.0.0.1:9997/api`），需在后端
`application-local.yml` 的 `wh.cors.allowed-origins` 里加入 `http://localhost:8083`。

## 进入方式

1. ERP 顶栏「久火云呼」图标 → 先调 `POST /api/wh/auth/entry-code` 拿一次性 `code`，
   再跳 `http://<addr>/workbench/home?code=<code>`（旧 `?token=` 兼容期仍可用，建议尽快切换）
2. 前端换发会话后立即把 `code`/`token` 从地址栏抹掉，令牌不进入 URL 历史与代理日志
3. 令牌失效时提示「登录状态已失效，请从 ERP 顶栏的「久火云呼」入口重新进入」
4. 平台内右上角「返回 ERP」可回到 ERP 系统

## 权限与安全约定

- **权限 fail-close**：`hasPerm()` 在当前端未配置权限、权限未加载或未授予时一律拒绝；
  工作台/企业端/平台端所有菜单页都在路由守卫里按 `permKey` 校验，不再只校验登录态。
- **F2（暂保留现状）**：账号没有绑定任何角色时，工作台回落到内置默认菜单，避免升级后坐席全部无法进入；
  该行为是刻意保留的兼容口径，后续如改为「无角色即拒绝」需要同步补默认角色数据。
- 令牌只在服务端 Redis，浏览器侧只有会话 Cookie；退出登录调用 `/wh/auth/logout` 销毁服务端会话。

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
├── router/index.js        路由、登录态与权限守卫
├── utils/auth.js          入口 code 换发、会话状态与 ERP 入口地址
├── utils/request.js       axios 封装（统一错误提示与 401 处理）
├── views/workbench/       11 个工作台端页面 + wh-ui.scss
├── views/admin/           6 个管理端页面
└── views/login.vue        无令牌时的引导页
```
