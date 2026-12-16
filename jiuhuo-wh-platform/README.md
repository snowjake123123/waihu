# 久火外呼平台 · 后端服务

外呼业务从 ERP 主服务中拆出的独立服务，负责外呼工作台（任务、名单、通话记录、电话授权、AI 分析、看板、日小结）、
平台管理端（云账号、应用与坐席、计费规则、用量流水、账单）以及线路对接与计费算账。

## 技术栈

- Spring Boot 2.7.9 / JDK 17
- MyBatis-Plus 3.5.14（含多租户插件）
- MySQL 8 + Redis
- Swagger 注解（`@Api` / `@ApiOperation`）

## 与 ERP 的关系

| 维度 | 方案 |
|---|---|
| 代码仓库 | 独立仓库，不依赖 ERP 的任何 Maven 构件 |
| 用户体系 | **共享**。直接读取 ERP 登录后写入的 Redis 会话 `jh_erp:ten:access_user:{token}`，无需二次登录 |
| 数据库 | **独立库** `jiuhuo_wh`。ERP 库只作为主数据来源，通过 ERP 开放接口读取，不直连 |
| 部署 | 独立进程、独立端口（默认 9997），可单独发版 |

## 目录结构

```
src/main/java/com/huake/erp/wh
├── WhPlatformApplication.java   启动类
├── auth/                        ERP 会话解析与登录拦截
├── config/                      租户插件、自动填充、跨域、异常
├── controller/                  工作台端 + 管理端接口
├── platform/                    线路适配（腾讯云 TCCC / 阿里云 CCC / 通用 HTTP / Mock）
├── service/                     计费、通话记录、任务、授权、AI 分析
└── entity / dao                 MyBatis-Plus 实体与 Mapper
```

## 本地启动

```bash
# 1. 确认 Redis 已启动（与 ERP 共用同一实例）
redis-cli ping

# 2. 本地联调配置：复制 application-local.yml.example 为 application-local.yml（已 gitignore），
#    数据库口令/地址通过 WH_DB_*、WH_REDIS_*、WH_ERP_BASE_URL 环境变量注入
mvn -DskipTests package
java -jar target/jiuhuo-wh-platform.jar --spring.profiles.active=local

# 3. 验证
curl http://localhost:9997/api/actuator/health
```

## 数据库独立库初始化

```bash
# DBA 执行（同一 MySQL 实例）
mysql -h <host> -u <admin> -p < db/01_create_database.sql
mysql -h <host> -u erp-test -p jiuhuo_wh < db/02_schema.sql
mysql -h <host> -u erp-test -p < db/03_migrate_from_erp.sql
```

建库、建表、迁移、校验四步的完整说明见 `db/README.md`。

## 主数据来源（不直连 ERP 库）

外呼平台只持有自己的业务数据；客户、供应商、物流公司、部门、员工仍归 ERP，通过转发 ERP 只读接口 `/wh/selector/**` 获取：

```yaml
wh:
  erp:
    base-url: http://<erp-host>:9999/api   # 留空则回退为本地库直查（仅联调使用）
```

转发时会透传当前请求的 `Authorization` 头，ERP 据此校验登录态与租户。ERP 侧由 `com.huake.erp.open.wh.WhOpenSelectorController` 提供该接口。

## CDR 回调（开放路径）

线路平台没有 ERP 登录态，回调走免登录白名单，地址为
`POST /api/wh/open/call/cdr-callback`（兼容旧地址 `/api/wh/call/cdr-callback`）。

**签名**

```text
canonical = timestamp + "\n" + nonce + "\n" + rawBody
X-Wh-Signature = hex(HMAC-SHA256(secret, canonical))
X-Wh-Timestamp = 毫秒或秒级时间戳（默认允许 5 分钟偏差）
X-Wh-Nonce     = 随机串，用于 Redis 5 分钟重放去重
```

- 密钥只读全局配置 `wh_config.tenant_id = 0` 的 `callback.sign.secret`，租户级同名配置不生效；
  也可用环境变量 `WH_CALLBACK_SECRET` 兜底。`/wh/config/save` 只允许平台管理员写该全局行。
- `wh.open.callback.required` 默认 `true`：未配置密钥时回调返回 **503** 并拒绝入库/计费，启动时打印告警。
- 密钥与开关本地缓存 60 秒；数据库不可用时回退环境变量，避免回调直接 500。
- nonce 通过 Redis 去重 5 分钟：验签时只检查是否已使用，**业务成功后才写入**；
  业务失败/409/5xx 不消费 nonce，线路可用同一 nonce 原样重试。Redis 不可用时降级为
  仅时间戳窗口校验并打印告警（多实例部署时需保证 Redis 可用）。
- 响应语义：签名/时间戳/nonce 不合法返回 **401**，密钥未就绪返回 **503**，报文错误 **400/422**，
  并发冲突 **409**，成功 **200**。线路侧通常对非 2xx 重试，因此临时故障不会被 200 静默吞掉。
- 回调只对 `CONNECTED` 计费，按最终时长重算并补差；非接通状态金额为 0。
- 转写占位依赖唯一键 `uk_wh_transcript_tenant_call (tenant_id, call_record_id, delete_flag)`，
  `delete_flag` 为 `NOT NULL DEFAULT 0`。存量库执行 `db/12_callback_hardening.sql`；
  已执行过旧版 12 脚本的环境执行 `db/13_transcript_unique_with_delete_flag.sql`；
  已执行过 12/13 的环境补执行 `db/14_transcript_delete_flag_not_null.sql`。
  脚本会先清理「存在活跃行时的软删副本」并按「有正文 > DONE > id 最小」去重，
  **执行前必须备份 `wh_transcript`**。
- 批量删除通话前会物理清理同通话的软删转写行，避免「活跃行 df=0 + 旧软删行 df=1」
  并存时改 `delete_flag` 撞唯一键。

## 相关仓库

| 仓库 | 说明 |
| --- | --- |
| `jiuhuo-wh-platform` | 本仓库：后端服务，默认端口 9997 |
| `jiuhuo-wh-platform-web` | 前端：工作台端 + 管理端，默认端口 8083 |

## 接口前缀

统一 `/api`，与 ERP 保持一致。

## 鉴权与跨域

- 浏览器侧不再持有 ERP 令牌：ERP 入口带一次性 `code`（`POST /wh/auth/entry-code` 签发），
  前端调 `/wh/auth/exchange` 换发 HttpOnly 会话 Cookie `WH_SESSION`，令牌只存在 Redis
  （`wh:auth:session:*`，TTL 见 `wh.auth.session-ttl-seconds`）。一次性 code 用 Lua 原子
  「GET+DEL」消费，兼容 Redis 6.2 以下的 `GETDEL` 缺失。
- 兼容期允许旧入口 `?token=` 当次换发会话（`wh.auth.legacy-token-entry`，ERP 切换完成后置 `false`）。
- 跨域默认关闭（同源部署，nginx 反代 `/api`）。需要跨域时显式配置 `wh.cors.allowed-origins`
  （逗号分隔完整来源），本地联调示例见 `application-local.yml.example`；不再使用任意来源 + credentials 的组合。
- 权限 fail-close：前端未配置/未加载/未授予权限一律拒绝。**F2 现状**：账号没有绑定任何角色时，
  工作台回落到内置默认菜单（兼容升级后的存量坐席），此行为刻意保留，后续收紧需先补默认角色数据。
