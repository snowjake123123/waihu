# 第六期「数据权限 + 坐席状态 UI + 真实环境」独立验证报告

- 验证对象：仓库 `waihu`，分支 `dev/data-scope`，HEAD `dbd9b30`（基线 `f86ac94`），bundle `dev-data-scope.bundle`
- 验证方式：本机真实 MySQL 8.0.46 + Redis 7.0.15 + 真实后端进程（`java -jar`）+ 前端 `dist` 静态代理，**未修改任何业务代码**
- 验证人：测试工程师（独立于开发自测）
- 结论：**有条件通过**（2 个需修复的问题，其中 1 个财务一致性问题；无阻断主链路的功能缺陷）

---

## 1. 环境与方法

| 项 | 内容 |
| --- | --- |
| 数据库 | MySQL 8.0.46，库 `jh-wh`（utf8mb4），账号 `wh_platform`，空库从零建库 |
| 缓存 | Redis 7.0.15（127.0.0.1:6379，空库） |
| 后端 | JDK 17.0.21.1 + Maven 3.9.16，`java -jar jiuhuo-wh-platform.jar`，端口 9997，`WH_CALLBACK_SECRET=e2e-secret` |
| 前端 | Node 22.23.4，`npm ci && npm run build`，`dist` 由本机静态代理（8083）挂载并把 `/api` 反代到 9997 |
| 账号/会话 | ERP 会话按真实结构写入 Redis（`jh_erp:ten:access_user:<token>` = `["类名",{...}]`）：租户管理员 90011/org100、坐席 90012/org200、组织主管 90013/org100、无角色 90014/org300，租户 9001 |
| 脚本 | 开发交付的 `e2e.py`（34 项，仅把 mysql CLI 改 PyMySQL、断言未动）+ 本次补充 `extra.py`（42 项）、`reg.py`（17 项）、SQL 执行器（支持 `DELIMITER`） |

---

## 2. 结果总览

| 验证项 | 结果 | 通过/总数 |
| --- | --- | --- |
| 建库 02+06~10、迁移 11→21 顺序两遍 | 通过 | 22/22 次脚本 rc=0 |
| 表数与关键列校验 | 通过 | 53 张表，关键列齐全 |
| 后端单测 `mvn test` | 通过 | 148/148 |
| 后端打包 `mvn package` | 通过 | BUILD SUCCESS，jar 62MB |
| 前端 `npm run build` | 通过 | dist 构建成功 |
| 端到端主链路（开发 e2e.py） | 通过 | 34/34 |
| 数据权限 / 平台白名单 / F2 / 后处理补充 | 通过 | 42/42 |
| 回归（登录、回调签名、线路、任务、后处理重试、看板） | 通过 | 17/17 |
| 坐席状态 UI 交互（真实浏览器） | 通过 | 6/6 步 |
| 真实 ASR 转写、ERP 写回、真实线路 | **阻塞（环境缺依赖）** | 见 §10 |

---

## 3. 建库与迁移

- 建库顺序：`02_schema.sql` → `06_role_access.sql` → `07_role_permission.sql` → `08_seat_app_and_arrears.sql` → `09_restricted_phone_and_script_doc.sql` → `10_call_task_import_policy.sql`，全部 rc=0（02 共 51 条语句）。确认 02 不含角色/坐席等表，开发报告「新库需补 06–10」的描述属实。
- `11 → 21` 共 11 个脚本顺序执行 **两遍**，22 次执行全部 `rc=0`，无报错、无手工修改（含 `11/12` 的 `DELIMITER $$` 存储过程、`15/18/20` 的 IF NOT EXISTS 动态 DDL）。
- 结果库 **53 张表**，与开发声明一致。
- 关键列核对：

| 表/列 | 实测 | 结论 |
| --- | --- | --- |
| `wh_call_record.answer_time` | datetime NULL | 存在，回调后落值（见 §7） |
| `wh_billing_usage.amount` | decimal(12,4) | 4 位，db/16 生效 |
| `wh_billing_invoice` | 含 total/min/seat/monthly/gross_profit/period_start_balance 等 | 完整 |
| `wh_role_permission` / `wh_role_access.data_scope` | 存在（varchar(16) NULL） | 完整 |
| `wh_seat` / `wh_seat_state` | 含 org_id、concurrency_used、current_call_id | 完整 |
| `wh_postcall_task` | 含 next_retry_time/retry_count/error_code/stage/status | 完整 |
| `wh_account_flow.amount` | **decimal(14,2)** | 与 4 位计费不匹配，见 Q1 |

---

## 4. 单元测试与构建

- `mvn test`：`Tests run: 148, Failures: 0, Errors: 0, Skipped: 0`，BUILD SUCCESS（与开发声明 148 一致，含 `WhDataScopeServiceTest` 9 例）。
- `mvn package`：BUILD SUCCESS，`target/jiuhuo-wh-platform.jar` 62MB，可直接启动。
- 前端 `npm ci`（80 包）+ `npm run build`：成功生成 `dist/`。

---

## 5. 端到端主链路（开发 e2e.py 复跑）

34 项全部 PASS，关键值：

| 组 | 实测 |
| --- | --- |
| A 登录 | `exchange` 200，`userinfo` userId=90011，会话走 `WH_SESSION` HttpOnly Cookie |
| B 坐席 | 初始 OFFLINE → 上线 IDLE → 心跳 200 |
| C 任务 | 建任务 200、派单取号 200、任务分页 total=1 |
| D 通话 | 发起 200；**通话中小休/下线均 4803**（"通话中禁止小休或下线"） |
| E CDR | 回调 200；时长 65s、费用 0.165；**nonce 重放 401**；回调后挂断 200（幂等）；坐席转 ACW |
| F 数据权限 | SELF：列表 total=0、跨账号详情 404、越权删除 403；DEPT：本组织通话 200、任务 total=1 |
| H F2 | 开关缺省：无角色账号 10 个默认菜单；置 false：菜单 0 个 |
| G 计费/账单 | 充值登记+确认；账单 total=0.165；收款；开票申请成功 |

> 说明：开发脚本里 `set_switch` 依赖 mysql CLI 且库名写死，本机无 mysql 客户端，等效改为 PyMySQL 直连；断言与流程未改动。

---

## 6. 数据权限补充验证（42 项，全部 PASS）

### 6.1 SELF / DEPT / ALL 三档（通话、任务、坐席）

| 用例 | 结果 |
| --- | --- |
| SELF 任务列表仅本人任务（total=1 且等于本人任务） | PASS |
| DEPT 任务列表仅本组织（total=1，跨组织不可见） | PASS |
| ALL 本租户全量（total=2） | PASS |
| SELF/DEPT 读他人、跨组织任务详情 → 404 | PASS |
| SELF 读本人任务详情 200 | PASS |
| SELF 越权删他人任务 403；DEPT 越权删跨组织任务 403；不存在任务 404 | PASS |
| SELF 为他人建任务 403（"只能创建自己的外呼任务"）；DEPT 跨组织建任务 403 | PASS |
| DEPT 建本组织任务 200 | PASS |
| SELF 通话列表含本人记录、详情 200；DEPT 读跨组织通话 404；ALL 任意可见 | PASS |
| DEPT 通话列表不含跨组织记录；越权删跨组织通话 403 | PASS |
| 坐席分页：DEPT 仅本组织（org=100）、SELF 仅本人坐席、ALL 全部；SELF 读他人坐席详情 404 | PASS |

### 6.2 角色数据范围配置覆盖启发式

| 用例 | 结果 |
| --- | --- |
| 角色 `data_scope=ALL` 覆盖角色名启发式（SELF 坐席看到 3 条任务） | PASS |
| 历史值 `ORG` 归一为 DEPT（只看到本组织 1 条） | PASS |
| 角色 `data_scope=SELF` 生效（只看到本人 1 条） | PASS |

### 6.3 平台白名单与平台端豁免

| 用例 | 结果 |
| --- | --- |
| 非平台管理员调 `/wh/platform/recharge/page` → 4603「不在外呼平台管理端白名单内」 | PASS |
| 白名单账号（wh_platform_admin）同接口 200 | PASS |
| 平台端 `/wh/platform/seat/page` 跨租户总览 200（租户内数据范围被豁免） | PASS |

### 6.4 F2 开关（`menu.default.when.no.role`）

| 用例 | 结果 |
| --- | --- |
| 未配置（默认开）：无角色账号 10 个默认菜单 | PASS（10） |
| 配 `false`：无角色账号空菜单 | PASS（0） |
| 配 `false`：租户管理员仍 `unrestricted=true`（不被锁死） | PASS |
| 角色已配置权限（1 个菜单）时按配置下发，不再兜底 10 个 | PASS |

---

## 7. 坐席状态 UI（真实浏览器，CDP 驱动本机 Chrome）

| 步骤 | 观察 | 结果 |
| --- | --- | --- |
| 工作台首屏 | 顶部状态条「已下线 / 点击「上线」开始接单」，上线/小休/下线三按钮 | PASS（图 01） |
| 点「上线」 | 变「已上线 / 心跳正常」+ toast「已切换为已上线」，左侧 8 个可见菜单 | PASS（图 02） |
| 点「小休」 | 变「小休中 / 小休中不参与派单」 | PASS（图 03） |
| 发起外呼后刷新 | 变「振铃中 / 通话中不可小休/下线」，小休/下线按钮置灰禁用 | PASS（图 04） |
| 无坐席档案账号（4804） | 状态条显示「未开通坐席」，不渲染操作按钮；页面提示「未授权」 | PASS（图 05） |
| F2 置 false 后无角色账号重载 | 菜单为空、自动跳转 `/login`（fail-close） | PASS（图 06，见 Q5 体验建议） |

截图：`test-plan/phase6-shots/01-offline.png` ~ `06-norole-switch-off.png`

---

## 8. 回归与计费/勾稽实测（17/17 PASS）

| 用例 | 结果 |
| --- | --- |
| 未登录访问 `/wh/record/page` → 401 | PASS |
| 回调签名错误 / 缺签名 / 时间戳超窗 → 401（错误提示分别为签名校验失败、签名校验失败、时间戳已过期） | PASS |
| 线路列表 `/wh/line/my` 200 | PASS |
| 任务暂停/继续/关闭/重开/进度 5 个动作全 200 | PASS |
| 后处理手动重试：FAILED+未来退避+旧错误码 → `next_retry_time/error_code/error_msg/start_time/finish_time` 全清空、`retry_count=0`、状态回 PENDING | PASS（三期 F1 修复未回归） |
| 后处理状态查询、通话分页、任务分页、账单分页、看板概览 | PASS |

计费实测：

- **6 秒切片**：65s → `billable_slices=11`，单价 0.15/分钟 → 0.165（11×0.015），与 `wh_billing_usage` 落库一致。
- **最低计费 30 秒**：8s 通话 → `billable_sec=30`、`slices=5`、金额 0.075（`WhBillingService.java:180` 默认 `minBillSec=30`）。
- **answer_time**：21 号脚本后 `wh_call_record.answer_time` 有值，且与 `call_time` 一致（本次 MOCK 平台无独立振铃时刻）。
- **勾稽**：`/wh/platform/reconcile/run` 可执行，返回 `status=PARTIAL`、`diffCount=2`（USAGE_BILL「缺少账单」= 用量晚于账单生成；ARREARS_BILL 欠费口径差异），属测试数据时序造成，未见守卫崩溃；受 Q1 影响，"余额=流水"在真实库上并不成立。

---

## 9. 问题清单

### Q1（严重度：高｜财务一致性｜真实库才暴露）账户流水精度 2 位与计费 4 位不一致，流水合计 ≠ 账户余额

- 现象：每笔欠费补缴流水 `wh_account_flow.amount` 被四舍五入到 2 位，而余额按 4 位累加，导致 `Σ(direction×amount) ≠ balance`。
- 复现（真实 MySQL，已完成）：
  1. 产生 3 笔 0.075 元的通话用量（8 秒/最低 30 秒计费）；
  2. 充值 100 元并确认到账，系统自动冲销欠费；
  3. `wh_account_flow` 三条 `ARREARS_PAY` 均为 **0.08**，账户余额 `99.7750`，流水净额合计 **99.76**，差 0.015（每笔最多 0.005）。
- 影响：账户流水与余额长期不平（每笔 6 秒切片计费都可能产生 0.005 级误差），`余额=流水` 勾稽恒等式失效，对账/开票金额与真实话费存在累积偏差；三期单测在 H2 未暴露该点。
- 位置：
  - `jiuhuo-wh-platform/db/20_billing_invoice_gap.sql:60`（`wh_account_flow.amount decimal(14,2)`，`balance_before/after` 同为 2 位）
  - `jiuhuo-wh-platform/db/16_billing_amount_precision.sql:11:25-29`（用量/欠费/账单已放宽到 4 位）
  - `jiuhuo-wh-platform/src/main/java/com/huake/erp/wh/service/WhAccountService.java:603-605`（`writeFlow` 统一 `scale2(amount/before/after)`）
- 建议：新增迁移把 `wh_account_flow.amount/balance_before/balance_after` 放宽到 `decimal(16,4)`，`writeFlow` 改为 scale4；同时明确"对外展示 2 位、账内 4 位"的口径。属于历史脚本（非本分支引入），但本期真实环境验证首次暴露。

### Q2（严重度：中高｜状态机/合规｜本分支新增链路暴露）小休中发起外呼，坐席状态停在 BREAK，通话中禁小休/下线失效

- 现象：坐席处于「小休(BREAK)」时发起外呼，通话记录正常落 DIALING，但坐席状态仍是 BREAK；此时调用下线**返回 200 成功**，`concurrency_used` 仍为 0。
- 复现（真实后端）：
  1. `POST /wh/seat/self/state {"state":"BREAK"}` → 200；
  2. `POST /wh/call/start` → 200，通话记录 DIALING；
  3. `GET /wh/seat/self/state` → 仍为 `BREAK`（未进 RINGING）；
  4. `POST /wh/seat/self/state {"state":"OFFLINE"}` → **200 成功**（应 4803）；
  5. 坐席状态与在途通话不一致，回调后 `releaseSeatAfterCall` 的 ACW 也静默失败；`max_concurrent` 计数不增长，并发上限失去约束。
- 影响：通话中「禁止小休/下线」的合规保护在「先小休再拨号」路径被绕过；坐席并发与话务统计失真；回调结束后坐席状态依赖人工纠正。
- 位置：
  - `WhSeatServiceImpl.java:79-85`（`TRANSITIONS` 中 `BREAK` 仅允许 `IDLE/OFFLINE`，无 `RINGING`）
  - `WhSeatServiceImpl.java:741-747`（`systemState` 对不允许的迁移直接 `return`，无日志无补偿）
  - `WhSeatServiceImpl.java:496-503`（`changeState` 的 4803 仅判 `RINGING/TALKING`，BREAK 不在其中）
  - `WhCallController.java:287`（拨号后 `systemState(..., "RINGING", ...)` 忽略失败）
- 建议：拨号前拒绝小休态（或先自动摘小休再置 RINGING），并让 `systemState` 失败落日志/告警；`changeState` 增加「存在未结束通话则禁止下线」的兜底判断（按 `current_call_id` 或未结通话查询）。

### Q3（严重度：低｜接口语义）切换不存在的线路返回业务码 500

- 现象：`POST /wh/line/select {"lineId":0}` 返回 `code=500, msg=线路不存在`。
- 影响：前端按 500 处理会走「系统异常」提示，语义不准确；不影响主流程。
- 位置：`WhLineService.java:1409`（`throw new IllegalStateException("线路不存在")`）+ `WhGlobalExceptionHandler.java:60-64`（`BaseResult.ofFail(msg)` 默认 500）。
- 建议：线路不存在改为 404/4606 业务码。

### Q4（严重度：低｜可维护性）06–10 建库脚本非幂等

- 现象：`07_role_permission.sql:27` 的 `ALTER TABLE wh_role_access ADD COLUMN data_scope` 无 `IF NOT EXISTS`，重复执行报 `1060 Duplicate column name`（本机实测）。本期要求的 11→21 两遍不受影响（全部 rc=0），但「新库脚本清单」若被重复执行会中断。
- 位置：`jiuhuo-wh-platform/db/07_role_permission.sql:27`
- 建议：db/README 明确 06–10 只在空库执行，或改为与 11/12 一致的动态 DDL。

### Q5（体验建议，非缺陷）F2 关闭后无角色账号直接落到 `/login`

- 现象：`menu.default.when.no.role=false` 时无角色账号打开工作台被重定向 `/login`，页面文案是「与 ERP 共用账号体系」，用户无法得知「已登录但无任何菜单授权」。
- 建议：改跳「无权限」页并提示联系管理员开通，避免被误判为掉登录。

---

## 10. 未验证 / 阻塞项（如实说明，不按通过计）

| 项 | 状态 | 原因与影响 |
| --- | --- | --- |
| 真实 ASR 录音转写 | **阻塞** | 无 `asr.apiKey`；回调录音地址不可达时 ASR 阶段按退避 FAILED（`RECORDING_UNAVAILABLE`），配置密钥后为 `ASR_UNAVAILABLE`。本期用「已就绪转写 + `postcall.autoTranscribe=false`」验证了 **SUMMARY 阶段真实执行成功并回写小结**，但真实录音→转写未验证 |
| ERP 写回（白名单/409/默认关闭） | 部分验证 | `postcall.erpWriteback.enabled` 默认关闭，实测不入队 `ERP_WRITEBACK`（PASS）；`wh.erp.base-url` 为空，真实写回与 409 语义未在真实环境复测（三期 H2 已覆盖） |
| 真实线路平台 | 阻塞 | 当前 MOCK 平台，线路选路/健康/计费成本联动未接真实线路 |
| ERP 登录入口（一次性 code） | 部分验证 | 环境无 ERP 登录，会话按真实 Redis 结构注入模拟；`exchange` 消费 code/旧 token 路径正常，ERP 侧签发未验证 |
| 前端全路由权限矩阵 | 抽验 | 仅验证工作台正常态、无角色 fail-close、坐席状态条；企业端/平台端逐页拦截未逐页点击（五期已覆盖，本轮未回归） |
| 多租户跨租户隔离 | 间接验证 | 依赖 MyBatis `TenantLineInnerInterceptor`，本轮所有请求均在租户 9001 内，未构造第二租户登录 |

---

## 11. 准入结论

**有条件通过。**

- 第六期交付的三块能力（数据权限 SELF/DEPT/ALL、坐席状态 UI、F2 默认菜单开关）在**真实 MySQL+Redis+真实后端**下功能正确：迁移两遍幂等、148 单测全绿、E2E 34 项、数据权限 42 项、回归 17 项、UI 6 步全部通过，未发现阻断主链路的功能缺陷。
- 但存在 **1 个财务一致性缺陷（Q1，高）** 和 **1 个状态机绕过缺陷（Q2，中高）**，建议修复并回归后再合并 main：
  1. Q1：`wh_account_flow` 金额/余额精度放宽到 4 位，重跑「充值→欠费冲销→流水=余额」用例；
  2. Q2：小休态拨号禁止（或先摘小休）＋`systemState` 失败留痕，重跑「小休→拨号→通话中下线」用例，期望 4803。
- Q3/Q4/Q5 可与下一批改动一并处理，不阻塞准入。
- 真实 ASR、ERP 写回、真实线路属环境阻塞项，需在联调环境补测后方可对生产宣告「后处理全链路可用」。
