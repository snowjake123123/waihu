# 外呼四期「前端安全与通话防篡改」验证报告

> 版本：v1.0（首轮验证）｜执行人：测试工程师（团队代理）｜执行日期：2026-12-16
> 被测代码：`dev/frontend-hardening` HEAD `4ac8544`（4 个提交：`ca515cf` 后端安全 → `5ac9285` 前端权限 → `a32f579` 部署文件 → `4ac8544` Redis 故障降级）。
> 取码方式：`frontend-hardening.bundle` 中直接取出 `dev/frontend-hardening`；另在 `0139f03` 工作树执行 `git apply frontend-hardening.patch` 后与分支树 `git diff` **完全为空**，补丁与分支等价。
> 约束：**未修改任何业务代码**（`/tmp/waihu-ts` 工作树保持干净）；测试工程 `/tmp/waihu-it5`、脚本 `/tmp/waihu-test` 均在工作区外；工作区仅新增本报告。

---

## 1. 结论速览

| 项 | 结果 |
|---|---|
| 后端单测 `mvn test` | **130/130 全绿**（22 个测试类，四期新增 20 条：`WhCallEndGuardTest` 6、`WhAuthControllerTest` 5、`WhAuthSessionServiceTest` 5、`WhCallControllerEndTest` 4） |
| 后端 `mvn -DskipTests package` | **成功**，`target/jiuhuo-wh-platform.jar` 64,158,829 bytes |
| 前端 `npm ci && npm run build` | **成功**（80 个包，`dist/` 正常产出） |
| 前端 `npm test`（Node 原生 test） | **8/8 通过**（`perm.test.mjs` 4 条 fail-close + `target-type.test.mjs` 4 条枚举兼容） |
| 后端集成用例（H2 MySQL 模式 + 真实 Mapper/Service/事务，四期专项） | **23/23 通过**（挂断 7、令牌 5、权限 5、档案归属 3、迁移 3） |
| 阻断级缺陷 | **0** |
| 严重度 P2 缺陷 | **0** |
| 建议改进 / 待产品确认（P3–P4） | **6 项**（见 §6，均不影响功能主路径） |
| 准入结论 | **准入通过**：四期六项验收点全部达成；上线前需补 2 项环境验证（21 号脚本真实 MySQL、Redis ≥ 6.2 确认）与 3 项产品口径确认 |

> 说明：本环境没有 MySQL/MariaDB/Redis/浏览器 ERP 会话，凡依赖这些外部件的部分都按「等价验证 + 如实标注」处理，未默认通过（详见 §7）。

---

## 2. 环境与执行方式

| 项 | 值 |
|---|---|
| JDK | Temurin 17.0.21.1+2（`/tmp/dl/jdk-17.0.21.1+2`） |
| Maven | 3.9.16，本地仓 `/tmp/m2repo`，镜像 aliyun，代理 `127.0.0.1:18080` |
| 前端 | Node 22.23.4 / npm 10.9.9，registry npmmirror |
| 数据库 | 无 MySQL/Docker；后端集成用 **H2 2.2.224 MySQL 兼容模式**：`jdbc:h2:mem:whit;MODE=MySQL;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DATABASE_TO_UPPER=FALSE;DB_CLOSE_DELAY=-1` |
| 结构来源 | 由 `db/02、05、06、07、08、09、10、11、12、13、14、15、16、17、18、19、20、21` 自动转换为 **53 张表**（脚本 `/tmp/waihu-test/gen_schema.py`），只做语法等价改写：`datetime/json/text→TIMESTAMP/CLOB`、去显示宽度/`unsigned`/`COMMENT`/`AFTER`/`GENERATED ... STORED`、表内 `KEY` 丢弃、`UNIQUE KEY`→独立唯一索引、`SET @c/PREPARE` 动态 DDL→`IF NOT EXISTS`、`MODIFY COLUMN`→`ALTER COLUMN SET DATA TYPE`；依赖生产存量数据的 `INSERT ... SELECT` 回填（`@row`、`CAST AS UNSIGNED`、`REGEXP_SUBSTR`、`UPDATE ... JOIN`）**不参与结构验证**，迁移幂等由测试侧 H2 等价语句覆盖 |
| 方言垫片 | 测试侧 MyBatis 拦截器：`DATE_SUB(NOW(), INTERVAL ? SECOND) → DATEADD('SECOND', -?, NOW())`、`CAST(x AS UNSIGNED) → CAST(x AS BIGINT)`，业务代码零改动 |
| Redis | 环境无 Redis：`Phase4AuthIT` 用 `@MockBean StringRedisTemplate` + 内存 Map 替身，**按真实语义**实现 `set/get/getAndDelete/delete`（一次性 code 用 `getAndDelete` 原子消费、退出登录真删除） |
| 外部依赖 | ERP 写回/ASR 未启用（`postcall.erp-writeback.enabled=false`）；定时任务初始延迟全部置 86400000ms，避免与用例互扰 |

执行命令：

```bash
export JAVA_HOME=/tmp/dl/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:/tmp/dl/apache-maven-3.9.16/bin:$PATH
# 单测（在 dev/frontend-hardening 工作树）
MAVEN_ARGS= mvn -B -s /tmp/waihu-test/settings.xml -gs /tmp/waihu-test/settings.xml test          # 130
MAVEN_ARGS= mvn -B -s /tmp/waihu-test/settings.xml -gs /tmp/waihu-test/settings.xml -DskipTests package
# 前端
cd jiuhuo-wh-platform-web && npm ci && npm run build && npm test                                   # build 成功 / 8 通过
# 四期集成（在 /tmp/waihu-it5，src/main 与 4ac8544 一致，仅 pom 增加 test 作用域 H2）
MAVEN_ARGS= mvn -B -s /tmp/waihu-test/settings.xml -gs /tmp/waihu-test/settings.xml -Dtest='Phase4*IT' test   # 23
```

---

## 3. 统计

| 类别 | 用例数 | 通过 | 失败 | 阻塞 |
|---|---|---|---|---|
| 后端单测（22 类） | 130 | 130 | 0 | 0 |
| 集成·挂断防篡改 `Phase4HangupIT` | 7 | 7 | 0 | 0 |
| 集成·权限 fail-close `Phase4PermIT` | 5 | 5 | 0 | 0 |
| 集成·令牌与会话 `Phase4AuthIT` | 5 | 5 | 0 | 0 |
| 集成·档案归属兼容 `Phase4TargetTypeIT` | 3 | 3 | 0 | 0 |
| 集成·21 号脚本与 answer_time `Phase4MigrationIT` | 3 | 3 | 0 | 0 |
| 前端 Node 单测 | 8 | 8 | 0 | 0 |
| **合计** | **161** | **161** | **0** | **0** |

---

## 4. 逐项验证证据

### 4.1 权限 fail-close（要求 1）

| 验收点 | 证据 | 结果 |
|---|---|---|
| 前端未配置 / 未加载 / 未授予一律拒绝 | `perm.test.mjs`：`hasPerm` 在无 localStorage、空 key、`null` key 时都返回 false；只放行显式授予的键；`filterMenuItems` 未配置返回空数组 | PASS（8/8） |
| 工作台 10 页路由拦截 | `router/index.js:104-115` 10 个页面全部带 `meta.permKey`（`home/task/record/restricted/script/dashboard/analysis/requirement/summary/reply`）；守卫 `router/index.js:252-263`：无权限→回退第一个有权限页面，全部无权限→`/login` 并提示联系管理员；侧栏 `layout/index.vue` 用 `filterMenuItems` 同步过滤 | PASS（代码审查 + 单测） |
| 企业端路由拦截 | 路由全部带 `permKey`（`router/index.js:121-130`）；守卫 245-250 先校验 `tenantAdmin`，非企业管理员直接回 `/workbench/home`；后端 `WhTenantAdminInterceptor` 兜底返回 4604 | PASS |
| 平台端路由拦截 | 路由全部带 `permKey`（`router/index.js:135-151`）；守卫 238-243 校验 `platformAdmin`（白名单 `wh_platform_admin` 或角色授权），非运营回工作台；后端 `WhAdminInterceptor` 兜底 | PASS |
| 后端权限下发 | `Phase4PermIT` P1：未配置租户的普通坐席拿到 **10 个** `menu.workbench.*` 默认菜单、`buttons` 为空、`PLATFORM` 为 `{menus:[],buttons:[]}`；P2：已配置角色只下发显式 2 个键，未授予的 `menu.workbench.record` **不兜底**；P3：其它租户的授权不影响本租户 | PASS（3/3） |
| 管理员 unrestricted | P4：`roleType=1`（租户超管）→ `TENANT.unrestricted=true`，`PLATFORM` 仍为空（不越权）；P5：`wh_platform_admin` 白名单账号 → `PLATFORM.unrestricted=true`，`TENANT` 仍受菜单约束 | PASS（2/2） |
| 租户默认菜单兜底是否合理 | 合理之处：升级后普通坐席不会被整体挡在门外，且 `21` 号脚本只给「已配置过 TENANT 权限」的角色补菜单，不凭空造数据。**边界问题**见 §6 F2（全部撤销不可表达、无角色账号也拿到默认菜单） | 有条件通过（待产品确认） |

### 4.2 令牌与会话（要求 2）

| 验收点 | 证据 | 结果 |
|---|---|---|
| `POST /wh/auth/entry-code` 生成 60s 一次性 code | `Phase4AuthIT.A4`：未登录调用返回 401；持会话 Cookie 调用返回 200，`data.expiresIn=60`，`code` 非空（`WhAuthSessionService` 32 字节 Base64URL，`entry-code-ttl-seconds` 默认 60，最小钳制 10） | PASS |
| `/wh/auth/exchange` 换发后只能用一次 | `A1`：首次换发 200，第二次同一 code 返回 **401**；Redis 侧走 `getAndDelete` 原子消费（`WhAuthSessionService.java:79`） | PASS |
| 会话走 HttpOnly Cookie | `A1`：`Set-Cookie` 含 `WH_SESSION=`、`HttpOnly`、`SameSite=Lax`、`Path=/`；`A2`：带 Cookie 访问 `/wh/auth/userinfo` 返回 200 且 userId 正确，不带 Cookie 返回 401；`A5`：退出登录下发 `Max-Age=0` 且服务端会话被删除，旧 Cookie 再访问为 401 | PASS（3/3） |
| 响应体 / URL 不再出现 token | `A1` 断言响应体既不含 ERP 令牌字面值也不含 `"token"` 字段；前端 `utils/auth.js` 只保留 `wh_platform_session=1` 登录标记，`request.js` 不再发送 `Authorization`；`router/index.js:218` 进入路由时**先** `history.replaceState` 抹掉 `code`，再发起换发 | PASS |
| 旧 `?token=` 兼容开关关闭后失效 | `A3`：开关 `true` 时 `{token}` 可换发并下发 Cookie；置 `false` 后同一请求返回 **401 且不下发 Cookie**（`WhAuthProperties.legacyTokenEntry` ← `wh.auth.legacy-token-entry`，默认 `true` 供切换期使用） | PASS |

### 4.3 挂断防篡改（要求 3）

| 验收点 | 证据 | 结果 |
|---|---|---|
| 客户端 `durationSec/duration` 被忽略，服务端计时 | `Phase4HangupIT.H1`：`call_time=now-120s`，客户端传 `durationSec=3/duration=3`，落库时长 **118–125s**（测得 120s），`answer_time` 被补记、`call_end_time` 非空、产生费用 | PASS |
| 按时长基准 `answer_time` 优先、否则 `call_time` | `H1`（无 answer_time→用 call_time）；`Phase4MigrationIT.M3`：预先写入 `answer_time=now-60s` 且 `call_time=now-300s`，挂断后时长 **58–63s**（测得 60s），证明优先用接通时间 | PASS（2/2） |
| 非法状态返回 4600 且不写库 | `H2`：`status=COMPLETED`（历史归一值，客户端不允许上传）→ 返回 **4600**「非法通话状态」，库内 `status=CALLING`、`duration=0`、`call_end_time=null`（`WhCallEndGuard.normalizeRequestedStatus` 白名单 CONNECTED/NO_ANSWER/BUSY/INVALID） | PASS |
| 非本人拒绝 | `H3`：A 发起的通话由 B 挂断 → 4600「只能结束本人发起的通话」；把 B 加入平台运营白名单后同一请求 200（运营可代操作） | PASS |
| 重复挂断幂等 | `H4`：首次挂断后把 `call_time` 再往前挪 10 分钟重复挂断 → 时长不变、`call_end_time` 不变（`WhCallEndGuard.finished` 早返回） | PASS |
| CDR 到达时长取大并补差 | `H5`：CDR 60s → 时长 60、费用 **0.12**；再回调 30s → 时长仍 60（只增不减）；再回调 120s → 时长 120、费用 **0.24**；`wh_billing_usage` 始终 **1 条**且 `amount=0.2400` | PASS |
| CDR 重复回调幂等 | `H6`：同一报文二次回调返回 `duplicate=true`，时长/费用不变，用量仍 1 条 | PASS |
| 6 秒切片回归 | `H7`：61 秒、单价 0.12 → 费用 **0.132**（4 位小数不丢分） | PASS |

### 4.4 档案枚举归一与历史兼容（要求 4）

| 验收点 | 证据 | 结果 |
|---|---|---|
| 写入归一 | `WhTargetType.normalize`：`CARRIER→LOGISTICS`、`DEALINGS→OTHER`、空值/未知值→`OTHER`；`WhCallController.start`（写 `target_type`）、`WhCallRecordServiceImpl.attachTarget`（默认 `CUSTOMER`）均走归一 | PASS（`Phase4TargetTypeIT.T3`） |
| 查询兼容历史值 | `T1`：库内 `LOGISTICS`+`CARRIER` 各 1 条，按 `LOGISTICS` 筛 **2 条**，按 `CARRIER` 筛也是 **2 条**；`T2`：`OTHER`+`DEALINGS` 同理各 **2 条**；`CUSTOMER` 1 条、无数据 `SUPPLIER` 0 条 | PASS |
| 展示兼容 | `label`：`CUSTOMER→客户`、`LOGISTICS/CARRIER→承运商`、`SUPPLIER→供货商`、`DEALINGS→服务商`、其它→其他；`canWriteFollowUp`、`Dashboard` 维度、AI 小结文案统一走 `WhTargetType` | PASS |
| 下拉数据源 | `WhSelectorController.archives` 增加 `case "CARRIER"` 与 `LOGISTICS` 同走 `selectLogistics`，历史任务不会落到客户下拉 | PASS（代码审查） |

### 4.5 21 号脚本可重复执行、answer_time 生效（要求 5）

| 断言 | 实际 | 结果 |
|---|---|---|
| `answer_time` 加列可重复执行 | H2 等价语句 `ADD COLUMN IF NOT EXISTS` 连续执行两次无报错，`INFORMATION_SCHEMA.COLUMNS` 中该列 **1 条** | PASS（`M1`） |
| 工作台默认菜单补齐幂等 | 角色已配置 `menu.workbench.home`+`menu.tenant.seat`，连续执行两次补齐：菜单数 **2 → 11 → 11**，`(tenant,role,perm_key)` 重复行 **0**；补齐只加缺失的 9 个，不重复插入已存在的 `home` | PASS（`M1`） |
| 不凭空造数据 | 库里没有任何 TENANT 配置时执行补齐脚本 → 插入 **0 行**（与脚本注释「从未配置过的租户由后端下发默认菜单」一致） | PASS（`M2`） |
| `answer_time` 生效 | 见 4.3「计时基准」`M3` | PASS |
| 结构转换可重复 | 由 18 个脚本生成的 53 张表结构文件，在 H2 连续执行两次均无错误 | PASS |

### 4.6 回归（要求 6）

| 项 | 证据 | 结果 |
|---|---|---|
| P0：CDR 回调幂等 + 计费 | `H5/H6/H7`（时长取大、补差、重复回调忽略、61s=0.132） | PASS |
| 后处理 / 账单 / 任务 / 坐席 / 线路 | 四期 `git diff --name-status 0139f03..4ac8544` 共 46 个文件，**未触碰** `WhCallTaskServiceImpl`、`WhTaskDispatchServiceImpl`、`WhSeatServiceImpl`、`WhLineRoutingService`、`WhLineHealthService`、`WhPostcallServiceImpl`（仅 `"OTHER".equals` → `WhTargetType.isOther`、手动重试补清 `duration_ms`）、`WhErpWritebackLog`（仅注释）、`WhBillingService`、账单/发票服务；130 单测中含任务 11、派发 8、坐席 8、选路 5、线路健康 6、CDR 9、后处理 15、计费 12、账单 4、发票 6、账户 6 全部通过 | PASS |
| 启动冒烟 | 每轮集成上下文（H2）正常启动，无 MyBatis 解析错误；`WhMapperMappingParseTest` 通过 | PASS |
| 旧 35 条集成用例 | 环境重建后原 `waihu-it5` 工程不存在，本轮按四期改造面重建 23 条（覆盖 P0 与四期全部改动点）；**上轮已闭环的三期 35 条未复跑**（见 §7 U4） | 部分未复跑（已说明） |

---

## 5. 变更面核查（46 文件）

| 模块 | 文件 | 核查结论 |
|---|---|---|
| 后端鉴权 | `auth/WhAuthSessionService`(新)、`WhAuthInterceptor`、`WhAuthProperties`、`WhWebConfig`、`WhAuthController` | 交换/退出免登录、其余全部鉴权；Cookie 优先 Authorization 头（CLI/开放接口不受影响） |
| 挂断 | `controller/WhCallController`、`support/WhCallEndGuard`(新) | 归属校验 → 状态白名单 → 幂等 → 服务端计时 → 计费 → 任务名单同步 → 后处理入队 |
| 档案归属 | `support/WhTargetType`(新)、`WhCallRecord`、`WhCallRecordServiceImpl`、`WhSelectorController`、`WhDashboardController`、`WhAiAnalysisServiceImpl` | 写入归一、查询 `IN(新值,历史值)`、展示兼容；`answer_time` 实体字段补齐 |
| 迁移 | `db/21_frontend_hardening.sql`(新)、`db/02_schema.sql`、`db/19_*.sql` | 02 增加 `answer_time` 列；21 加列 + 注释收敛 + 菜单补齐，均可重复执行 |
| 前端 | `utils/perm.js`、`utils/auth.js`、`utils/request.js`、`utils/wh-target-type.js`(新)、`router/index.js`、`layout/index.vue`、`views/workbench/*`、`views/admin/cli`、`api/wh/index.js` | 令牌彻底移出浏览器存储；权限 fail-close；档案枚举单一来源 |
| 部署 | `Dockerfile`、`nginx.conf`、`.env.example`、`vite.config.js`、`package.json` | 新增 `npm test` 脚本；构建产物正常 |

---

## 6. 问题清单

> 本轮**无阻断（P0/P1）与严重（P2）缺陷**；以下为建议改进与待产品确认项，均已在实测中复现或由代码路径确认。

### F1（P3，建议修复）同一通话第二次结算时欠费明细插入撞唯一键被吞掉，账户欠费与欠费明细不一致

| 项 | 内容 |
|---|---|
| 现象 | 账户余额为 0 时，同一通话先按 60s 结算、CDR 补到 120s 再结算：日志出现 `话费结算失败但不影响通话，callRecordId=… amount=0.1200 … wh_arrears_uk_arrears_call`；账户 `arrears_amount` 累加到 0.24，但 `wh_arrears` 只有 0.12 一条明细 |
| 复现 | 集成 `Phase4HangupIT.H5` 执行日志（`/tmp/waihu-test/it-run.log`）即出现；也可用「先手动挂断（settle 一次）→ CDR 带更长时长（settle 第二次，delta>0）」复现 |
| 影响 | 话单费用、用量金额正确；**欠费明细少记一次差额**，账户欠费与流水汇总不平，影响财务对账与欠费追缴凭证。不影响通话与计费主流程 |
| 代码位置 | `service/WhBillingService.java:262-267`（delta>0 时调用 `settleFunds` 并 `catch` 只打 warn）、`WhBillingService.java:364-381`（每次结算都 `insert` 一条 `wh_arrears`，表上有 `uk_arrears_call(call_record_id, delete_flag)`） |
| 建议 | 欠费改为「按通话 upsert + 累加 amount」或按 `(call_record_id, status)` 先查后增量；同时把 catch 里裸吞异常改为记录可观测指标 |

### F2（P3，待产品确认）权限「全部撤销」不可表达；无角色账号仍拿到工作台默认菜单

| 项 | 内容 |
|---|---|
| 现象 | ① 某租户曾配置过 TENANT 权限、后来把某角色菜单全部删除（行全删）→ `userPerms` 返回 `null` → 该角色重新获得 10 个默认工作台菜单；② 账号 `roleList` 为空（未分配任何角色）→ 同样返回 `null` → 获得 10 个默认菜单 |
| 影响 | 与「fail-close」目标存在偏差：管理员以为已收回权限，实际仍可进工作台。属安全可见性/合规层面的边界问题，不涉及数据越权（接口仍校验登录态与数据范围） |
| 代码位置 | `controller/WhAuthController.java:211-230`（`tenantPerms`/`defaultTenantPerm`）、`service/WhRolePermissionService.java:45-47`（`null` 表示「该端从未配置」）、`db/21_frontend_hardening.sql:40-61`（只补已配置角色） |
| 建议 | 增加「租户已启用权限管理」标记（或保存空权限时写哨兵行），让 `null` 只表示真正未配置；无角色账号应下发空权限 |

### F3（P3，待产品确认）计时基准优先 `call_time`，且 CDR 不回写 `answer_time`，振铃时间会计入话费

| 项 | 内容 |
|---|---|
| 现象 | 手动挂断首次 CONNECTED 时 `answer_time` 被写成 `call_time`（`WhCallController.java:348-349`），随后 CDR 回调只更新状态/时长/费用，**不更新 `answer_time`**（`WhCallCdrServiceImpl.java:200-224` 的 UpdateWrapper 无该列）；因此若线路侧振铃 40s 才接通，前端挂断的时长会包含振铃时间 |
| 影响 | 计费口径可能偏高（按「接通计费」的合同口径）；与契约「优先 answer_time、无则 call_time」并不矛盾，但依赖平台是否先回传接通信号 |
| 建议 | 明确「无接通信号时按 call_time 计时」是否为产品预期；若否，挂断仅在已有 answer_time 时启用计时，或允许 CDR 回写 `answer_time` |

### F4（P3，待产品确认）文案口径变化：供应商→供货商、物流服务商→承运商、单位同事→其他

| 项 | 内容 |
|---|---|
| 现象 | `WhTargetType.label` 统一后，管理看板维度名由「供应商 / 物流服务商」变为「供货商 / 承运商」（`WhDashboardController.java:377-383`）；联系人选择页与任务页的 `OTHER` 由「单位同事」显示为「其他」（`utils/wh-target-type.js`、`ContactPicker.vue`，仅同事场景用 `isColleague` 单独提示） |
| 影响 | 报表/界面文案变化，历史截图与培训材料需同步；功能无影响 |
| 建议 | 产品确认文案，必要时把 `label()` 的展示文案与存储枚举解耦 |

### F5（P4，上线检查项）Redis `GETDEL` 需 6.2+；CORS 凭证 + 任意来源

| 项 | 内容 |
|---|---|
| 现象 | 一次性 code 消费用 `opsForValue().getAndDelete`（`WhAuthSessionService.java:79`），Redis < 6.2 会抛异常→按 `401` 拒绝，表现为「入口链接已失效」，且入口 code 不会被消费（可重试，但换发功能整体不可用）；`WhWebConfig.java:82-88` 为 `allowedOriginPatterns("*") + allowCredentials(true)` |
| 影响 | 老版本 Redis 直接阻断登录入口；CORS 放开叠加 Cookie 凭证，虽有 `SameSite=Lax` 缓解，仍建议收敛 |
| 建议 | 上线前确认 Redis 版本（或将消费改为 `GET`+`DEL` 的 Lua 脚本/事务）；CORS 白名单化 |

### F6（P4，建议）前端仍保留 `?token=` 分支

| 项 | 内容 |
|---|---|
| 现象 | `router/index.js:214-225` 仍读取 `to.query.token` 并调用 `exchange({token})`；后端开关关闭后该路径必然 401，前端提示「入口链接已失效」。抹除参数用 `history.replaceState`，但首帧 URL 仍可能进入反向代理访问日志 |
| 影响 | 低（功能上已由后端开关控死）；残留代码与日志可达性 |
| 建议 | ERP 全量切到 `?code=` 后删除前端 token 分支 |

---

## 7. 未验证 / 阻塞项（不改变本轮结论，但上线前必须补）

| # | 未验证项 | 原因 | 建议 |
|---|---|---|---|
| U1 | **21 号脚本在真实 MySQL 8.0 执行** | 环境无 MySQL/MariaDB/Docker；H2 只能等价验证（加列判断、`NOT EXISTS` 去重） | 预发库按「空库 → 重复执行 → 造一条已配置角色再执行」三步验证，重点看 `PREPARE/EXECUTE`、`UUID_SHORT()` 主键唯一性、`ALTER ... MODIFY` 锁窗口与 `answer_time` 的 `AFTER call_end_time` 位置 |
| U2 | **真实 Redis 行为**（TTL 到期、`GETDEL` 原子性、会话续期） | 环境无 Redis；用内存替身验证了「一次性消费/删除/命中」语义 | 联调环境验证 60s code 过期、8h 会话过期、Redis 重启后会话失效（降级为 401） |
| U3 | **浏览器端到端路由拦截**（10 页工作台 / 企业端 / 平台端真实跳转与侧栏） | 无浏览器 ERP 会话（需 ERP 登录态 + Redis），本轮以「路由/守卫/侧栏代码审查 + `perm.test.mjs` + 后端 `userinfo` 集成」替代 | 联调环境按「无权限账号逐页直达 URL」做一轮手工冒烟，重点验回退页面与提示文案 |
| U4 | 上轮 35 条三期集成用例未复跑 | 环境重建，原测试工程丢失；本轮按四期改动面重建 23 条 | 若需要全量回归，可在预发环境对后处理/账单/任务/坐席/线路各跑一轮接口级冒烟 |
| U5 | 线路平台真实挂断（`platform.hangup`）与 CDR 乱序并发 | 无真实线路/`MOCK` 平台下的并发回调 | 联调环境用真实线路复测「先挂断后 CDR」「CDR 早于挂断」两种时序 |
| U6 | 测试期观测：上下文启动瞬间 `WhLineHealthJob`（无 `initialDelay`）在库未初始化时执行一次并报 `wh_config` 不存在 | 测试环境时序（`@BeforeEach` 才建表）；生产库已存在，不影响结论 | 无需修复；如介意可在测试 profile 关闭该 job |

---

## 8. 准入结论

**准入通过（可放行）**：四期六项验收点（权限 fail-close、令牌一次性 code + HttpOnly 会话、挂断防篡改、档案枚举归一、21 号脚本、回归）全部有实测证据；后端 130 单测 + 23 条集成 + 前端 8 条单测全绿，package 与前端 build 成功，**无阻断/严重缺陷**。

放行前需完成：

1. **必做（环境）**：U1 预发库执行 21 号脚本（含重复执行）；U2 确认 Redis ≥ 6.2 并验证 code 60s/会话 8h 过期；U3 无权限账号路由手工冒烟。
2. **建议同批裁决（产品/开发）**：F1 欠费明细补差（建议修，涉及财务对账）；F2 权限「全部撤销/无角色」语义；F3 振铃时间是否计入话费；F4 文案口径。
3. **后续清理**：F5 CORS/Redis 版本检查、F6 前端 token 分支下线。

> 度量口径：本轮「通过」= 有实测断言或可定位代码证据；「未验证」单列且不计入通过率。
