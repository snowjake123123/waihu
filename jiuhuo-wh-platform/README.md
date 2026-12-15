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

# 2. 本地联调配置（见 application-local.yml，库指向测试库；生产用 --spring.profiles.active=prod 连独立库）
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

## 相关仓库

| 仓库 | 说明 |
| --- | --- |
| `jiuhuo-wh-platform` | 本仓库：后端服务，默认端口 9997 |
| `jiuhuo-wh-platform-web` | 前端：工作台端 + 管理端，默认端口 8083 |

## 接口前缀

统一 `/api`，与 ERP 保持一致；令牌放在 `Authorization: Bearer {token}`。
