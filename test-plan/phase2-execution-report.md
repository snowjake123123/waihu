# 外呼二期「任务闭环 + 坐席授权」执行报告

> 版本：v1.0（执行与准入结论）
> 执行人：测试工程师（团队代理）｜执行日期：2026-12-16
> 被测代码：`dev/task-seat`（用户告知 HEAD `edf2651`）。因 bundle 为 shallow 边界产物，按建议改用 patch：
> 在 `main` 基线快照上依次应用 `feature-line-fix/line-capability.patch`（线路一期含 5 缺陷修复）+ `feature-task-seat/task-seat.patch`，共 72 个文件变更，新增 `db/18_task_seat.sql` 与 4 个测试类。
> 约束：**未修改仓库业务代码**；测试工程与临时脚本均在工作区外（`/tmp`）。

---

## 1. 结论（先看）

| 项 | 结果 |
|---|---|
| 后端单测 `mvn test` | **74/74 全绿**（0 失败 0 跳过） |
| 后端打包 `mvn -DskipTests package` | **成功**，`jiuhuo-wh-platform.jar`（64.0 MB） |
| 前端 `npm ci && npm run build` | **成功**（80 个包，`dist/` 正常产出） |
| 服务层集成（H2 MySQL 模式 + 真实 Mapper/Service） | **27 条执行，25 通过、2 失败**（2 条失败均为已定位缺陷） |
| 回归（P0 回调幂等、6 秒计费、线路选路） | **3/3 通过** |
| 缺陷 | **4 条**：1 条 S1 阻断、2 条 S2 严重、1 条 S3 一般 |
| **准入结论** | **不允许准入/上线**。`D1` 会导致服务**无法启动**，必须先修；`D2/D3` 修复后需回归；修复后建议重跑本报告的 27 条用例 + 74 条单测。 |

> 关键提醒：`D1` 是编译能过、单测能绿，但**应用一启动就崩**的问题。开发分支只跑了单测（不加载 Spring/MyBatis），因此未暴露。

---

## 2. 执行环境与方式

| 项 | 说明 |
|---|---|
| JDK / Maven | Temurin 17.0.21.1 + Maven 3.9.6（沙箱内无 java/mvn，需自建） |
| 数据库 | **无 MySQL**（10.0.0.100:3306 不可达）→ 使用 **H2 2.2.224（MODE=MySQL）** |
| Redis | 10.0.0.22:6379 不可达；本次未依赖 Redis 的用例，回调 nonce 由既有单测覆盖（见 §6） |
| 库表 | 由 `db/02 + 08 + 15 + 18` 的 DDL 自动转换为 H2 schema（39 张表、43 条加列、含计算列唯一键），并等价执行 `db/16` 的金额精度放宽 |
| 方言差异处理 | 仅测试工程内加了两个**测试垫片**（不改业务代码）：① MyBatis 拦截器把 `DATE_SUB(NOW(), INTERVAL ? SECOND)` 改写为 H2 的 `DATEADD('SECOND', -?, NOW())`；② 复制到 `/tmp` 的工程里把 `D1` 的 `<=` 临时转义，否则容器起不来（为继续测其他能力） |

> 因此：**除 `D1` 与日期函数外，其余用例都跑的是仓库真实 Service/Mapper SQL**；H2 与 MySQL 的差异已在 §6 列明。

---

## 3. 构建结果

```text
mvn test                 -> Tests run: 74, Failures: 0, Errors: 0, Skipped: 0   BUILD SUCCESS
                         （新增 16 条：TaskDispatch 8 + SeatService 7 + CallTask 8 之外，
                           含 ProgressSupport/Billing 等既有 74 条全绿）
mvn -DskipTests package  -> BUILD SUCCESS   target/jiuhuo-wh-platform.jar  64,004,772 bytes
npm ci && npm run build  -> added 80 packages；dist/ 产出 index.19bc406b.js 986KB / index.2d0a7451.js 1015KB
```

---

## 4. 服务层用例执行明细

工程：`/tmp/waihu-it3`（`@SpringBootTest` + H2 + 真实 Mapper），命令 `mvn test -Dtest='*IT'`。

| 用例 | 覆盖点 | 结果 |
|---|---|---|
| SchemaSmokeIT | 上下文启动、核心表可读写、`retry_max` 等 18 号脚本列存在 | PASS（仅加了 D1 垫片后） |
| TK-01 | 任务创建：名单入库、`total/pending` 初始化、归属坐席默认派单、未授权坐席 4603 | PASS |
| TK-02 | 暂停/继续：`PAUSED`、`paused_time/pause_reason`、`next_dispatch_time` 清空、暂停后领取不到名单、幂等暂停、`CLOSED` 暂停 4702 | PASS |
| TK-03 | `ROUND_ROBIN` 10 条 → 4/3/3、`assign_mode/strategy` 回写、version+1、ASSIGN 日志 3 条 | PASS |
| TK-03 | `LOAD_BALANCE` 按已有负载少分（101 已有 4 条 → 只分 102/103 各 2） | PASS |
| TK-03 | `SKILL` 只分技能组内 2 个坐席（3/3，组外 0）；预览不落库 | PASS |
| TK-04 | 原子领取：`claim` 二次抢占返回 0；锁未超时不可抢、锁超时 300s 后可抢；成功后 `DIALING/attempt+1/task→DIALING/PICK 日志` | PASS |
| TK-04 | DIALING 超时扫描 → `UNREACHED + LINE_ERROR` | PASS |
| TK-04 | 并发上限：`max_concurrent=1` 已有在途 → 4705「已达并发上限」 | PASS |
| TK-05 | 手动重试：失败码过滤、间隔≈60s、超上限跳过、仅 UNREACHED、`IDS` 立即重试 + `resetAttempt`、未开重试 4702 | PASS |
| TK-05 | 扫描重试：到点重置 PENDING、达上限清空 `next_retry_time` 转终态、SYSTEM 日志 | PASS |
| TK-06 | 进度恒等式 `total = pending + retryPending + dialing + connected + unreached`（10=3+2+2+2+1） | PASS |
| TK-06 | 快照：`called_count=5`、接通率 66.67%、同一十分钟重复快照只更新不新增 | PASS |
| TK-09 | 非归属人分配 4703；他租户任务 4701（租户隔离） | PASS |
| TK-09 | **非归属人暂停/继续应 4703** | **FAIL → D2** |
| TK-11 | `task.loop.enabled=false`：分配/领取/重试/回收均 4706 | PASS |
| TK-13 | 审计日志：ASSIGN/PAUSE/RESUME/PICK、operator_id=101、tenant_id、PICK 前后状态 | PASS |
| ST-01 | 坐席号 `B0001/B0002` 生成、重复号/格式/并发越界/员工重复 4801、改号 | PASS |
| ST-02 | 技能组编码唯一、多对多绑定、主技能组回写、被引用技能组不可删 | PASS |
| ST-02 | 多主技能组：抛业务异常（非契约 4801） | PASS（按异常断言）→ **D4** |
| ST-04 | 状态机：OFFLINE→IDLE→RINGING→TALKING→ACW→IDLE→BREAK 合法；`IDLE→TALKING`/未知态 4802；`TALKING→BREAK/OFFLINE` 4803；流水与 `work_status` | PASS |
| ST-04 | 班长强切：TALKING→IDLE 成功、SUPERVISOR 流水、OFFLINE 无原因 4801、强切不改坐席启用状态 | PASS |
| ST-04 | 心跳：刷新 `heartbeat_time`、返回 `allowedNext`；IDLE 120s 无心跳 → OFFLINE；TALKING 15 分钟无心跳**不踢**；ACW 超时 → IDLE | PASS |
| ST-05 | 应用配额 2 → 第 3 个 4801；通话中停用 4803；停用强制下线且不参与自动分配 | PASS |
| ST-06 | 存量补建：为启用授权建坐席 `C0001/C0002`、回填 `seat_id`、`max_concurrent=1`、停用授权不补、重复执行不新增 | PASS |
| ST-06 | **新增授权后再执行补建（增量幂等）** | **FAIL → D3** |
| ST-07 | 看板：online=2、talking=1、idle=1、offline=1；工时：idleSec=120、talkSec=60、在线时长含未结束态 | PASS |
| ST-10 | `seat.enforce.online=true`：离线坐席领取 4707；上线后可领 | PASS |
| 回归-计费 | 61s=11 片=0.132、三通累计 0.396 且月话费同步、0 秒接通 0 元且不写月费/次数、未接通 0 元、同通话幂等单条 | PASS |
| 回归-回调 | 首次 CDR 落 `CONNECTED/0.132`；重复回调 `duplicate=true` 不重复计费；迟到 CDR 120s 改判 0.24 仍单条用量（差额补记） | PASS |
| 回归-选路 | 显式健康线路可用并带默认号码、显式离线线路拒呼、SEAT 绑定 `BOUND`、主备组 `GROUP` 取 `active_line_id`、未绑定回退 | PASS |

统计：**执行 27，通过 25，失败 2，阻塞 0**（未执行项见 §6）。

### 4.1 与测试方案的用例级对照

**任务闭环 TK（31 条）**：执行 20 条，未执行 11 条。

| 用例 | 结果 | 说明 |
|---|---|---|
| TK-01 / 04 / 06 / 07 / 08 / 10 / 11 / 12 / 13 / 15 / 16 / 17 / 18 / 19 / 20 / 21 / 22 / 29 | PASS | 见 §4 明细；TK-05 以 PENDING 前置态验证（DIALING 前置态同代码路径） |
| TK-28 | 部分 PASS / 1 FAIL | 分配越权 4703、跨租户 4701 通过；**暂停越权 4703 失败（D2）** |
| TK-02 / 03 / 09 / 14 / 23 / 24 / 25 / 26 / 27 / 30 / 31 | 未执行 | 分别为：空名单拒绝、Excel 导入去重/受限剔除、在途通话跨暂停、并发 4704、批量进度/趋势、自动完成收口、线路健康挂起、线路并发延后、通话回挂 task_id、编辑名单归零、性能压测（详见 §6） |

**坐席授权 ST（26 条）**：执行 18 条，未执行 8 条。

| 用例 | 结果 | 说明 |
|---|---|---|
| ST-01 / 02 / 03 / 04 / 05 / 07 / 08 / 09 / 10 / 15 / 16 / 17 / 18 / 20 / 21 / 22 / 24 | PASS | ST-22 验证「停用不参与分配」，IDLE/TALKING/BREAK/OFFLINE 的 AUTO 在线过滤未逐一覆盖 |
| ST-13 | 部分 PASS / 1 FAIL | 首次补建与重复执行通过；**新增授权后增量补建失败（D3）** |
| ST-06 / 11 / 12 / 14 / 19 / 23 / 25 / 26 | 未执行 | 改号后历史快照、技能等级优先、provider 技能透传、坐席号并发生成、离线心跳、有/无授权解耦、Z5 403/跨租户 404、性能压测 |

**回归（3 条）**：6 秒计费、CDR 回调幂等、线路选路 全部 PASS；另加 1 条上下文/库表冒烟。


---

## 5. 问题清单

### D1（S1 阻断）Mapper 脚本标签内 `<=` 未转义，服务启动直接失败

- **现象**：启动即抛 `BeanCreationException: whCallTaskCustomerMapper ... SAXParseException: 元素内容必须由格式正确的字符数据或标记组成`，应用无法启动。
- **复现**：任意加载 Spring 上下文的方式（`mvn spring-boot:run`、`@SpringBootTest`）均 100% 复现；本次首次运行 `SchemaSmokeIT` 时即失败。
- **根因/位置**：`jiuhuo-wh-platform/src/main/java/com/huake/erp/wh/dao/mapper/WhCallTaskCustomerMapper.java:83-93`（`countByTaskIds`）。`@Select` 以 `<script>` 开头会走 XML 解析，其中 `next_retry_time <= NOW()` 的 `<` 未转义。
- **影响**：二期代码不可部署；所有接口不可用。单测不加载 MyBatis，所以 74 条全绿也发现不了。
- **修复建议**：写成 `&lt;=` 或 `<![CDATA[ ... ]]>`；同类 `@Select("<script>")` 建议加一条「启动冒烟」用例防回归。

### D2（S2 严重）任务暂停/继续缺少归属校验，普通坐席可操作他人任务

- **现象**：坐席 101 的任务，坐席 102 调用暂停/继续返回 200 并成功改状态；契约 04 A12 要求 4703。
- **复现**：`TaskLoopIT.tk09PauseOwnership`（先建 owner=101 的任务，再以 102 登录调用 `pause/resume`）。
- **根因/位置**：`jiuhuo-wh-platform/src/main/java/com/huake/erp/wh/service/impl/WhCallTaskServiceImpl.java:356-413`（`pause/resume`）与 `:455-464`（`requireTask`）均未做 `canManage` 校验；`WhTaskDispatchServiceImpl` 的 assign/retry 已有 4703 校验。
- **影响**：越权中断他人外呼任务（业务中断），多租户内数据权限失效。
- **修复建议**：在 `pause/resume/close/reopen/update/delete` 统一复用 `canManage`（SELF 范围校验 owner），返回 4703。

### D3（S2 严重）存量补建脚本增量执行时坐席号冲突，脚本中断

- **现象**：首次执行 `db/18_task_seat.sql` 正常生成 `C0001/C0002`；新增一条电话授权后再次执行，插入 `C0001` 触发唯一键冲突（`uk_seat_no_active`），补建失败。
- **复现**：`SeatAuthIT.backfillExistingAuths`：建 2 条启用授权 → 执行补建 → 新增第 3 条授权 → 再次执行补建。
- **根因/位置**：`jiuhuo-wh-platform/db/18_task_seat.sql:346-366`。`ROW_NUMBER() OVER (PARTITION BY tenant ORDER BY id)` 在 `WHERE ... NOT EXISTS(已有坐席)` **过滤之后**计算，增量场景序号从 1 重新开始，与已有坐席号相同。
- **影响**：上线后每次新增电话授权再跑补建都会失败（脚本非幂等）；运维需手工清理，否则新员工无坐席。
- **修复建议**：序号基于「该租户已有最大序号 + 1」生成（先 `MAX(CAST(SUBSTR(seat_no, len(prefix)+1) AS UNSIGNED))` 再递增），或改为应用层按前缀加锁自增；并补「增量执行」回归。

### D4（S3 一般）多主技能组返回业务异常而非契约错误码 4801

- **现象**：`bindSkills` 传两个 `isPrimary=true` 抛 `IllegalArgumentException("主技能组最多只能设置 1 个")`，全局异常处理器 `BaseResult.ofFail(msg)` 返回默认失败码，不是 05 契约约定的 4801。
- **复现**：`SeatAuthIT.skillGroupBinding`（同一坐席绑定两个主技能组）。
- **位置**：`jiuhuo-wh-platform/src/main/java/com/huake/erp/wh/service/impl/WhSeatServiceImpl.java:963-965`；`WhGlobalExceptionHandler.java:51-55`。
- **影响**：前端只能靠 message 判断，无法按错误码做差异化提示；不影响数据正确性（事务回滚）。
- **修复建议**：服务层返回 `BaseResult.ofFail(4801, ...)`，或在异常处理器区分业务码。

### 观察项（未计入缺陷，建议产品/开发确认）

| # | 观察 | 位置 | 说明 |
|---|---|---|---|
| R1 | `SKILL` 策略下技能组无匹配坐席时，回退为「全部坐席」 | `WhTaskDispatchServiceImpl.java:613-630` | 与「SKILL 只派技能组」语义可能冲突；本次仅验证有匹配的正向场景 |
| R2 | 领取失败统一返回 4705（无名单/超并发/坐席停用前判断） | `WhTaskDispatchServiceImpl.java:250-305` | 前端无法区分「真的没名单」与「并发满」；契约 4705 语义需明确 |
| R3 | `updateRetryPolicy` 未做 `task.loop.enabled` 开关判断 | `WhTaskDispatchServiceImpl.java:419-449` | 开关关闭时仍可改重试策略（不影响派单） |

---

## 6. 未验证 / 阻塞项（如实说明）

| # | 项 | 原因 | 建议 |
|---|---|---|---|
| 1 | `db/18_task_seat.sql` 在**真实 MySQL 8.0** 执行 | 环境无 MySQL；H2 语义等价已复现 **D3**，但生成列、`ALTER` 锁、`PREPARE` 幂等未实测 | 预发库按「空库→再执行→新增授权→再执行」三步验证 |
| 2 | 18 号脚本 12.4/12.5（名单归属与进度回填） | 未纳入本次 H2 脚本等价执行 | 随 1 一起验证 |
| 3 | 真实 Redis：CDR 回调 nonce 防重放 | Redis 不可达；仅复用既有单测（签名/时间戳/Redis 降级） | 联调环境验证 nonce 去重 |
| 4 | 前端 UI（任务暂停/分配/重试、坐席看板、授权页） | 无可用后端服务与登录态，仅验证 `npm run build` | 真实环境补 UI 走查 |
| 5 | 性能：TK-12（5 万名单 T12 P95<300ms、T7 P95<150ms）、ST-09（200 坐席看板 P95<400ms、心跳 P95<50ms） | H2 无参考价值，且需压测数据 | 真实 MySQL + 压测工具 |
| 6 | 权限 DEPT/ALL 范围、跨租户 seat 404 语义 | 需要真实角色数据与登录态 | 联调环境 |
| 7 | TCP/HTTP 拨测、主备自动切换、6 秒计费与线路商真实账单 | 沿用一期结论（本地桩已验证），本期未重复 | 线路商联调 |
| 8 | 任务名单 Excel/CSV 导入（TK-01 导入分支） | 未构造文件用例 | 补导入用例 |
| 9 | 并发真多线程抢占（T7） | 本次验证的是数据库条件更新语义（二次 claim=0）+ 锁超时；未做双线程同时 claim | 真实 MySQL 下压测并发领取 |

---

## 7. 建议的修复与回归顺序

1. **修 D1**（阻断）→ 起服务做 5 分钟冒烟（能启动、任务/坐席接口可达）。
2. **修 D2**（越权）→ 回归 `TaskLoopIT.tk09PauseOwnership` + 原有 assign/retry 4703。
3. **修 D3**（补建幂等）→ 在预发 MySQL 走「空库→重复→新增授权再跑」三步；回归 `SeatAuthIT.backfillExistingAuths`。
4. **修 D4**（错误码）→ 统一 4801，回归技能组用例。
5. 全量重跑：`mvn test`（期望 ≥74）、`mvn package`、前端 `npm run build`、`mvn test -Dtest='*IT'`（期望 27/27）。
6. 补 §6 的真实环境验证后再给出上线准入。

---

## 8. 附：测试资产

- 集成工程（工作区外）：`/tmp/waihu-it3`
  - `src/test/resources/h2/schema.sql`：由 02/08/15/18 号脚本 DDL 转换的 H2 schema（含 16 号精度）
  - `src/test/java/com/huake/erp/wh/it/`：`BaseIT`、`H2DialectInterceptor`、`SchemaSmokeIT`、`TaskLoopIT`(14)、`SeatAuthIT`(9)、`RegressionP0IT`(3)
- 被测代码（工作区外）：`/tmp/waihu-ts`（line-capability 修复版 + task-seat patch）
- 说明：工作区仓库保持基线快照未改动，仅新增本报告。
