# 外呼平台独立数据库

外呼平台与 ERP 主服务**共用用户体系（同一套登录令牌与 Redis 会话）**，但**数据存储完全独立**：运行期只连 `jh-wh`，不读写 ERP 库。

## 当前环境（已建成并完成迁移）

| 项 | 值 |
| --- | --- |
| 实例 | `<db-host>:3306`（newtest / `biz-uat`，MySQL 8.0.13） |
| 库名 | `jh-wh`（utf8mb4 / utf8mb4_0900_ai_ci） |
| 应用账号 | `wh_platform` / `<db-password>`（`GRANT ALL ON jh-wh.*`） |
| 表数量 | 23 张（`wh_` 前缀） |
| 迁移来源 | `<erp-db-host>:6033 / jh-erp-tmp3 / erp-test` |
| 迁移结果 | 430 行，**23/23 表行数一致** |

ERP 库 `jh-erp-tmp3` 的 23 张 `wh_` 表**不再被外呼服务读写**（已用 `information_schema.PROCESSLIST` 验证：`jh-wh` 上只有来自应用主机的 `wh_platform` 连接，`jh-erp-tmp3` 上已无来自应用主机的连接）。

## 为什么建库要在 MySQL 主机上做

上一套实例 `<erp-db-host>` 只对内网暴露 ProxySQL 的 `6033`，其 `mysql_users` 未登记 `root`，客户端用 root 连接一律 `1045 ProxySQL Error`；`3306` 对外返回 `10061`，`6032` 管理口仅本机可连。`erp-test` 全局权限只有 `USAGE + SHOW_ROUTINE`（建库需全局 `CREATE`），库级 `ALL` 只覆盖 `jh-erp-*` 与 `test-*` 白名单，**新建任何库名都是 `1044`**。

因此改用 `<db-host>:3306` 的 root 通道（全权），建库与授权一次完成。

## 文件说明

| 文件 | 作用 |
| --- | --- |
| `02_schema.sql` | 23 张表结构与索引（源库导出，49 条语句） |
| `migrate_cross_instance.py` | **跨实例迁移 + 校验**：`<erp-db-host>:6033/jh-erp-tmp3` → `<db-host>:3306/jh-wh`，逐表搬运并比对行数 |
| `03_migrate_from_erp.sql` | 同实例跨库迁移写法（源/目标在同实例时使用） |
| `04_verify.sql` | 同实例逐表行数比对 |
| `run_migration.py` | 同实例建表+迁移+校验工具（目标同为 `<erp-db-host>` 时可用） |
| `00_bootstrap_root.sql` | 旧实例（`<erp-db-host>`）建库脚本，需本机 root 执行；本次未采用，留作参考 |
| `01_create_database.sql` | `jh-wh` 同义建库脚本（含账号与授权，可直接在 <db-host> 执行） |

## 重建步骤（换环境时照此执行）

```bash
# 1. 建库与账号（在 <db-host> 上用 root 执行）
mysql -h<db-host> -P3306 -uroot -p < db/01_create_database.sql

# 2. 建表
python -c "import pymysql,re;s=open('db/02_schema.sql',encoding='utf-8').read()"   # 或直接用 db/migrate_cross_instance.py 前先手动执行建表
#   实际推荐：先跑 build_schema（建表），再跑 migrate（搬数据）

# 3. 迁移 + 校验
python db/migrate_cross_instance.py
```

`migrate_cross_instance.py` 的源/目标连接常量在文件头部，切生产时替换 `SRC` 与 `DST` 即可。

## 连接配置

`src/main/resources/application.yml` 默认：

```yaml
spring:
  datasource:
    url: jdbc:mysql://<db-host>:3306/jh-wh?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false&rewriteBatchedStatements=true
    username: ${WH_DB_USER:wh_platform}
    password: ${WH_DB_PASSWORD:}
```

本地实际账号密码写在 `application-local.yml`（gitignore，不入库），profile 由 `WH_PROFILE` 控制，默认 `local`。

## 主数据仍归 ERP

客户、供应商、物流公司、部门、员工等主数据不复制，通过 ERP 开放接口 `/wh/selector/**` 实时读取，请求的 `Authorization` 头原样透传：

```yaml
wh:
  erp:
    base-url: http://<erp-host>:9999/api
```

**这是接口转发，不是数据库直连**，满足"外呼库与 ERP 库物理隔离"的要求。
