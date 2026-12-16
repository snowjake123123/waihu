# 外呼系统一期功能测试方案与用例

> 文档版本：v0.2（04/05 契约已回填，可作本期提测基线）
> 编写：测试工程师（团队代理）
> 编写日期：2026-12-16（v0.2 同日更新）
> 代码基线：`waihu` main `dab9dff`（工作区当前分支 `trae/agent-2959cf2589b91e79`，与 main 同一提交，无本地改动）
> 本阶段定位：**只出测试文档，不修改代码、不对未完成功能下缺陷结论**

---

## 0. 交付摘要（先看结论）

### 0.1 输入资料核验结果（如实说明）

| 输入 | 期望路径 | 实际状态 | 对测试设计的影响 |
|---|---|---|---|
| 线路能力设计 | `design/03-line-design.md` | **存在**，52KB，含 8 张新表 DDL、L/N/G/P/H/S/B/W 共 25 个接口、健康状态机、切换策略、6 秒计费完整公式 | 线路组与计费组验收点可直接引用，用例可精确到字段与阈值 |
| 任务闭环契约 | `design/04-task-loop-contract.md` | **已生成**（2026-12-16 09:46，364 行）：状态机含 `PAUSED`、T1–T14 接口与 4701–4706 错误码、`wh_task_dispatch_log`、进度口径公式、A1–A12 验收要点 | 任务组用例已按契约回填前置条件、接口路径与验收点，去掉「暂定」标注 |
| 坐席授权契约 | `design/05-seat-auth-contract.md` | **已生成**（2026-12-16 09:46，371 行）：`wh_seat`/技能组/状态三组表、S1–S7/K1–K4/Z1–Z7 接口、4801–4803 错误码、B1–B14 验收要点 | 坐席组用例已按契约回填，并纳入坐席号生成与存量补建口径 |
| 原型 v1.0 | `waihu-prototype/prototype-v1.0.html` | **存在**，含「线路设置」「坐席授权」「呼叫任务」「费用明细」等章节 | 用于页面字段、状态词表、交互约束与验收场景 |

> 结论：**四块能力均有正式设计依据**。线路按 03、任务闭环按 04、坐席授权按 05、6 秒计费按 03 §4.5 + 本期已定口径（§0.5）；验收点不再有「暂定」项。

### 0.2 仓库现状与一期的差距（用例可执行性判断依据）

| 能力 | 现状（实测代码） | 一期目标 | 当前用例可执行性 |
|---|---|---|---|
| 线路档案/号码/费率/绑定 | 全仓无 `wh_line*` 表、无实体、无接口；线路被拆在 `wh_platform_account` + `wh_platform_app` + `wh_config` | 8 张新表 + 25 个接口 + 平台端页面 | **全部 BLOCKED**（等 DDL 与接口） |
| 拨测/健康/主备 | 无拨测表、无健康快照、无巡检 Job、无切换逻辑 | `WhLineHealthJob` + 状态机 + 切换审计 | **全部 BLOCKED** |
| 选路 | `WhPlatformResolver` 按「应用 → 租户 config → 全局 config → 默认 MOCK」解析；`wh_call_record` 无 `line_id` | 双读兼容 + 开关回退 + 线路快照 | **全部 BLOCKED**（P4） |
| 任务闭环 | 仅 `create/update/page/detail/close/reopen/delete/import`；`close` 写 `CLOSED`、`reopen` 写 `PENDING`；**无暂停/继续、无自动分配、无重试、无进度引擎**，`called_count/connected_count` 无代码写入 | 按 04 补 T1–T14、`PAUSED`、`wh_task_dispatch_log`、`task_id` 回挂 | 契约已就绪，代码未实现：执行期能力 **BLOCKED**；创建/编辑/导入可回归 |
| 坐席授权 | `wh_phone_auth` 字段：`user_id/user_name/display_phone/app_id/auth_status/month_fee/...`；**无坐席号、无技能组、无并发、无在线状态** | 按 05 新增 `wh_seat*` 五表 + S/K/Z 接口 + `phone_auth.seat_id` | 契约已就绪，代码未实现：坐席号/技能组/并发/在线 **BLOCKED**；配额与启停可回归 |
| 6 秒计费 | `WhBillingService.charge` 用 `(durationSec+59)/60` 按分钟进位；`usage_date/period` 取 `new Date()`；`amount` 保留 2 位 | 6 秒切片 + 线路费率 + 按 `call_time` 归月 | **BLOCKED**（P4），但公式与边界用例可先写好 |
| CDR 回调 | `/wh/call/cdr-callback` 仍在 `WhAuthInterceptor` 拦截范围（`WhWebConfig` 仅放行 `/wh/open/**`） | R3：迁出登录拦截 | 真实回调类用例 **BLOCKED** |

### 0.3 本次环境实测（未执行用例，如实说明）

在**本任务沙箱**内实测：

| 检查项 | 结果 |
|---|---|
| `java` / `mvn` / `mysql` 客户端 | **均不存在**（无法编译、跑单测、直连库） |
| `node` | v22.23.4 可用 |
| MySQL `10.0.0.100:3306` | **不可达**（TCP 连接失败） |
| Redis `10.0.0.22:6379` | **不可达** |
| ERP `127.0.0.1:9999` | **不可达**（连接被拒绝） |

> 因此本文**只交付方案与用例，未执行任何用例**；第 4 节列明环境依赖与搭建方式，第 7 节列明不可自动化部分。不将「无法执行」记为通过。

### 0.4 设计/原型中发现的口径冲突（需产品与架构确认，直接影响预期结果）

| # | 冲突点 | 证据 | 影响 |
|---|---|---|---|
| C1 | 原型费用金额与「0.12 元/分钟 + 6 秒切片」不自洽 | 原型「4 分 12 秒（252s）→ ¥0.84」；按 03 公式应为 `ceil(252/6)=42 片 × 0.012 = 0.504`。「2 分 18 秒（138s）→ ¥0.48」，按公式应为 `23 × 0.012 = 0.276` | 原型不能作为金额断言基准，**必须以 03 §4.5.1 公式为准**；需产品确认是否原型金额为示意 |
| C2 | `wh_billing_usage.amount` 现有精度 `decimal(12,2)`，与「中间结果保留 6 位、出账只四舍五入一次」冲突 | 03 §2.4 未放宽 `amount`，§4.5.1 ⑤ 要求 6 位中间值 | 逐通落 2 位会丢精度（61s：0.132→0.13），月度按通累加与按切片重算会出现偏差，可能突破 1% 对账阈值（小单场景） |
| C3 | 通话状态词表不统一 | `wh_call_record.status` 默认 `COMPLETED`；`WhCallController` 写 `DIALING/CONNECTED/NO_ANSWER/INVALID`；03 用 `NO_ANSWER/BUSY/INVALID` 判未接通 | 「是否接通」判定规则未冻结前，未接通不计费用例无法给出唯一预期 |
| C4 | 录音/计费防篡改 | `/wh/call/end` 由坐席登录态调用，`durationSec`、`status` 直接取请求体并触发 `charge` | 坐席可伪造时长/状态影响计费，属资金风险，建议列 P0 安全用例并要求服务端以 CDR 为准 |
| C5 | CDR 补正时长后金额不重算 | `charge` 以 `call_record_id` 幂等，命中已有 usage 直接返回原金额 | 迟到 CDR 修正 `duration_sec` 后金额不变，与「按实际时长计费」存在冲突，需在 04/计费口径中明确 |

### 0.5 本期已定口径（直接作为用例预期基线，不再作为待确认项）

| # | 口径 | 定稿内容 | 落地用例 |
|---|---|---|---|
| R1 | 线路商结算切片 | **线路商同样按 6 秒切片结算**；客户费与线路成本共用同一套切片结果，**单一口径，不建「对客 6 秒/对成本 60 秒」双轨** | LN-C01/C05、BL-05、BL-13、BL-14、BL-19 |
| R2 | 坐席号生成 | 坐席号 = **应用前缀（`wh_platform_app.seat_no_prefix`）+ 序号**（如 `A001`），租户内唯一、生成过程并发安全 | ST-01、ST-12、ST-13 |
| R3 | 存量补建 | 对 `wh_phone_auth`（`auth_status=1`）**幂等补建** `wh_seat` 并回填 `seat_id`；重复执行不新增、不覆盖已有坐席号 | ST-13 |
| R4 | 默认并发 | `max_concurrent` **默认 1**，取值 [1,10]；超出 `app.seat_quota` 返回 4801 | ST-01、ST-06、ST-07、TK-18 |

---

## 1. 测试目标与范围

### 1.1 目标

1. 验证一期四块能力满足 03 设计与原型验收：**线路能力、任务执行闭环、坐席授权、6 秒计费**。
2. 优先保障三类高风险：**资金正确性（计费/成本/账单）、多租户数据隔离、存量拨号不被新选路打断**。
3. 给出可复用的用例资产与准出标准，支撑后续按 P1→P4 分批提测。

### 1.2 范围内

| 域 | 覆盖内容 |
|---|---|
| 线路能力 | 线路档案与归属、号码（DID）池、主备组、成本费率、拨测、健康状态机、主备切换与回切、选路与拨号衔接 |
| 任务闭环 | 暂停/继续、自动分配、失败重试、进度与完成判定、任务指定线路、并发/防重 |
| 坐席授权 | 坐席号、技能组、并发上限、在线状态、配额与启停、与电话授权/外显号的关系 |
| 计费 | 6 秒切片、最低计费、未接通、费率取值、跨时段、跨月归属、幂等、账单汇总、对账、开关回退 |

### 1.3 范围外（本期不做，避免误判）

- 真实 SIP 中继注册与信令（03 §8-2 明确建议一期不做）。
- 密钥加密存储改造（R2，独立推进）；本期只测「出参脱敏」。
- 历史账单重算（03 明确不重算，只测「不重算」这一行为）。
- 未实现功能的缺陷判定：功能未合入时用例状态记 **BLOCKED**，不记 FAIL。
- 商务定价决策（6 秒口径导致收入下降约 45% 是否调价）——非测试可判定，仅输出数据。

---

## 2. 测试策略

### 2.1 分层策略

| 层级 | 对象 | 手段 | 适用用例 |
|---|---|---|---|
| L1 单元 | 健康判定纯函数、6 秒切片计算、费率解析排序、状态机迁移 | JUnit 5 + 注入固定时钟 | LN-E01~E09、LN-C02~C05、BL-01~J07 |
| L2 接口/服务 | 线路 CRUD、拨测、切换、绑定、任务接口、计费落账 | HTTP + JSON（Postman/pytest/requests），直连测试库校验落库 | 大部分 |
| L3 前端 | 平台端线路页、工作台线路状态条、坐席授权页、任务页 | 手工 + 浏览器自动化（Playwright） | UI 类 |
| L4 演练 | 停端口→健康变 OFFLINE→自动切备→恢复回切 | 环境级故障注入 | LN-E12、LN-F06、LN-F11 |

### 2.2 关键测试手法

1. **开关矩阵**：`line.routing.enabled`（false/true）、`line.billing.step`（6/60）、`line.probe.enabled`（false/true）、组 `failover_mode`（AUTO/MANUAL）、`failback_mode`（AUTO/MANUAL），做 2×2×2 组合，重点验证「默认关」「一键回退」。
2. **时间控制**：冷却期（`switch_cooldown_sec`）、稳定期（`recover_stable_sec`）、跨月、费率生效期不能等真实时间。优先直接改库字段（`last_switch_time`、`state_change_time`、`effective_from`），其次要求开发提供可注入 `Clock` 的单测入口；**不得为测试在生产代码里加后门**。
3. **线路模拟三件套**：
   - `MOCK`（`MockCallPlatform`）：验证编排与落库，不能验证真实时长与 CDR。
   - `GENERIC_HTTP` + 本地 stub：可控 200/4xx/超时/业务码错误，可控 CDR 回调 `duration/status`。
   - 本地 TCP 监听端口：起停模拟探活通断。
4. **对账自校验**：无线路商账单时，用「按通话逐条重算」与「按切片汇总」两条路径互相校验，差异应为 0；有账单时再比对三方。
5. **数据隔离验证**：所有涉及 `wh_line*`、`wh_call_record`、`wh_billing_usage` 的查询，必须用 T1/T2 两个租户交叉验证，且覆盖「定时任务无登录态」场景。

### 2.3 缺陷分级

| 级别 | 定义 | 示例 |
|---|---|---|
| S1 阻断 | 资金错账、跨租户数据泄露、存量拨号全面失败、数据不可恢复 | 计费串租户；开关关闭后仍走新选路导致拨号失败 |
| S2 严重 | 核心闭环不可用或结果错误，但有绕行 | 主线路 OFFLINE 不切备；暂停后仍派单；6 秒切片金额算错 |
| S3 一般 | 局部功能/展示错误，不影响主流程 | 健康灯颜色错；拨测历史少一条 |
| S4 轻微 | 文案、排序、样式 | 提示语不通顺 |

---

## 3. 验收点清单（AC）

> 来源标记：`[D]`=03 线路设计；`04`=任务闭环契约；`05`=坐席授权契约；`[P]`=原型；`[C]`=现状代码推断；`已定口径`=§0.5。

### 3.1 线路能力

| AC | 验收点 | 来源 | 阶段 |
|---|---|---|---|
| AC-LN-01 | 线路档案可新增/编辑/启停/逻辑删除；`line_code` 全局唯一 | D | P1 |
| AC-LN-02 | 归属（PLATFORM/TENANT + tenant/org + 负责人）可维护，且按租户隔离 | D | P1 |
| AC-LN-03 | 一线路多号码，默认外显至多 1 个，默认号码不可直接删 | D | P1 |
| AC-LN-04 | 线路成本费率按「线路×方向×时段×优先级」解析并快照落库 | D | P1/P4 |
| AC-LN-05 | 手动/定时拨测产生 `wh_line_probe` 并刷新 `wh_line_health` | D | P2 |
| AC-LN-06 | 健康状态机五态迁移与阈值判定正确 | D | P2 |
| AC-LN-07 | 主线路故障按 AUTO 策略切备，仅切健康备线，受冷却约束，写 `wh_line_event` | D | P3 |
| AC-LN-08 | 回切受 MANUAL/AUTO、稳定时长、冷却约束，不震荡 | D | P3 |
| AC-LN-09 | 选路顺序：显式 `line_id` > SEAT > ORG > TASK > 组 `active_line_id` > 旧 Resolver 兜底 | D | P4 |
| AC-LN-10 | `line.routing.enabled=false` 时立即回退旧解析（R20），不发版 | D | P4 |
| AC-LN-11 | 线路 OFFLINE 拒拨并提示；DEGRADED 允许但打标 | D | P4 |
| AC-LN-12 | 通话记录落 `line_id/line_code/route_mode`，CDR 回调不覆盖线路快照 | D | P4 |
| AC-LN-13 | 巡检任务显式 `bind/clear` 租户，无登录态不跨租户 | D | P2 |
| AC-LN-14 | 线路 `concurrency_limit`/`qps_limit` 生效，超限延后不失败 | D | P4 |

### 3.2 任务执行闭环（依据 04 契约）

| AC | 验收点 | 来源 | 阶段 |
|---|---|---|---|
| AC-TK-01 | 任务创建/编辑/名单导入校验（必填、去重、剔除受限）保持可用 | 04 §0 + 现状 | 现状 |
| AC-TK-02 | 新增 `PAUSED`：`PENDING/DIALING→PAUSED→PENDING`，暂停停止派单、进度不丢、在途通话不受影响；非法态返回 4702 | 04 §2.1 | 本期 |
| AC-TK-03 | 自动分配 T5/T6：`ROUND_ROBIN/LOAD_BALANCE/SKILL` 三策略，单事务，`unassignedRemain` 正确，版本冲突 4704 | 04 §2.2 | 本期 |
| AC-TK-04 | 原子领取 T7：并发无重复派单，锁 2 分钟超时释放，并发超限 4705 | 04 §2.2 | 本期 |
| AC-TK-05 | 重试 T9/T10/T11：`retry_max/retry_interval_sec/retry_only_unreached` 生效，达上限进终态 | 04 §2.3 | 本期 |
| AC-TK-06 | 进度 T12/T13/T14：`total=pending+dialing+connected+unreached`，口径公式与快照趋势一致 | 04 §2.4 | 本期 |
| AC-TK-07 | 任务指定线路/组时，派单前校验线路健康；异常挂起并标原因 | 03 §4.6 | P4 |
| AC-TK-08 | 线路并发超限时任务延后而非失败 | 03 §4.6 | P4 |
| AC-TK-09 | 越权 4703、跨租户 `taskId` 返回 4701（不泄露存在性） | 04 A12 | 本期 |
| AC-TK-10 | 通话记录回挂任务：`wh_call_record.task_id/task_name` 正确（补齐 G1） | 04 §1.5/A10 | 本期 |
| AC-TK-11 | 开关 `task.loop.enabled=false` 时 T1/T2/T5/T7/T9 返回 4706，前端隐藏入口 | 04 §4 | 本期 |
| AC-TK-12 | 性能：5 万名单 `T12` P95<300ms、`T7` P95<150ms | 04 A11 | 本期 |
| AC-TK-13 | 分配/暂停/重试均写 `wh_task_dispatch_log`，可追溯操作人、来源、前后状态 | 04 §1.3 | 本期 |

### 3.3 坐席授权（依据 05 契约）

| AC | 验收点 | 来源 | 阶段 |
|---|---|---|---|
| AC-ST-01 | 坐席档案 `wh_seat` 与坐席号：租户内唯一、格式 `^[A-Za-z0-9_-]{2,32}$`、不可直接 update，改号走 S7 并审计 | 05 §2.1 | 本期 |
| AC-ST-02 | 技能组模型：`wh_seat_skill` + `wh_seat_skill_rel`（多对多、等级、主技能组唯一），`provider_skill_id` 优先、config 兜底 | 05 §2.2 | 本期 |
| AC-ST-03 | 坐席并发：`max_concurrent` 默认 1、取值 [1,10]，领取超限返回 4705 | 05 §2.4 | 本期 |
| AC-ST-04 | 在线状态机 OFFLINE/IDLE/RINGING/TALKING/ACW/BREAK：非法流转 4802、通话中小休或下线 4803、心跳 90s 超时置 OFFLINE | 05 §2.3 | 本期 |
| AC-ST-05 | 配额与启停：超 `app.seat_quota` 返回 4801；停用强制下线且不参与分配 | 05 §2.1/§2.4 | 本期 |
| AC-ST-06 | 坐席号按「应用前缀 + 序号」生成；存量电话授权幂等补建（`seat_id` 回填、`max_concurrent=1`、重复执行不新增不覆盖） | 05 §4 + 已定口径 | 本期 |
| AC-ST-07 | 状态看板 Z4/Z6 与工时报表 Z7 准确，`wh_seat_state_log` 时长可汇总 | 05 §2.3 | 本期 |
| AC-ST-08 | 越权：普通坐席调 Z5 返回 403；跨租户 `seatId` 返回 404 语义 | 05 B13 | 本期 |
| AC-ST-09 | 性能：状态看板 200 坐席 P95<400ms，心跳 P95<50ms | 05 B14 | 本期 |
| AC-ST-10 | 电话授权与坐席解耦：有坐席无授权可登录不可拨；有授权无坐席按 `seat.enforce.online` 开关决定 | 05 B11 | 本期 |

### 3.4 6 秒计费

| AC | 验收点 | 来源 | 阶段 |
|---|---|---|---|
| AC-BL-01 | `billable_sec = max(duration, min_bill_sec)`（仅接通）；`slices = ceil(billable_sec/6)` | D | P4 |
| AC-BL-02 | 未接通（NO_ANSWER/BUSY/INVALID）不计费、不收最低消费 | D | P4 |
| AC-BL-03 | `price_per_slice = unit_price/10`；金额与 `min_charge` 取大 | D | P4 |
| AC-BL-04 | 客户费与线路成本同切片，可算毛利 | D | P4 |
| AC-BL-05 | 费率解析：租户精确 > 通用；priority 降序；生效日；id 兜底 | D | P4 |
| AC-BL-06 | 跨时段 SPLIT 逐片、FIRST 首片定档 | D | P4 |
| AC-BL-07 | 归属月取 `call_time`；迟到 CDR 不改已 PAID 账单 | D | P4 |
| AC-BL-08 | 同一 `call_record_id` 只落一条 usage（幂等） | C+D | P4 |
| AC-BL-09 | `line.billing.step=60` 可回退旧口径，历史不重算 | D | P4 |
| AC-BL-10 | 账单汇总分钟/成本/迟到单数正确 | D | P4 |
| AC-BL-11 | 日/月对账差异 ≤1%，超阈值告警 | D | P4 |
| AC-BL-12 | 试呼成本只落 `wh_line_probe.cost`，不进客户账单 | D | P4 |
| AC-BL-13 | 线路商结算同为 6 秒切片，成本与收入单一口径，不建「对客 6 秒/对成本 60 秒」双轨 | 已定口径 | P4 |

---

## 4. 测试环境与依赖

### 4.1 组件清单

| 组件 | 版本/地址 | 用途 | 备注 |
|---|---|---|---|
| 后端 | Java 17 + Spring Boot 2.7.9，`http://<host>:9997/api` | 被测服务 | `server.servlet.context-path=/api` |
| 前端 | Vue 3 + Vite 2，`http://<host>:8083` | 页面验证 | `npm run dev`，`/api` 代理到 9997 |
| MySQL | 8.0，`10.0.0.100:3306/jh-wh`（`wh_platform`） | 业务库 | 需执行 `db/02_schema.sql` + **待产出的 `12_line_capability.sql`** |
| Redis | 6+，`10.0.0.22:6379` **db15** | 仅 ERP 登录态共享（`jh_erp:ten:access_user:<token>`） | 一期线路健康不依赖 Redis；若后续引入必须独立 db 或 key 前缀，禁止与 ERP 混用 |
| ERP 主数据 | `http://127.0.0.1:9999/api`，经 `/wh/selector/*` | 员工/组织/部门来源 | 不可用时本地库兜底，需明确兜底数据 |
| 线路模拟 | `MOCK` / `GENERIC_HTTP` + 本地 stub | 拨号、探活、CDR | 一期无 SIP 信令模拟 |
| 工具链 | Maven、JUnit 5、pytest/requests、Playwright | 单测/接口/UI | 本沙箱**缺 java/mvn**，需另备执行环境 |

### 4.2 测试账号与数据准备

| 类型 | 准备内容 |
|---|---|
| 平台管理员 | 在 `wh_platform_admin` 白名单登记，或角色打开「允许登录运营平台」 |
| 租户 | T1=`1900000000000000001`（主测），T2=`1900000000000000002`（隔离验证），各绑定 1 个组织 |
| 坐席 | 应用 A（`seat_no_prefix=A`，`seat_quota=4`）；S1=`A001`（电销一组 level5，`max_concurrent=1`）、S2=`A002`（电销一组 level3，并发 2）、S3 停用、S4 未授权、S5 有坐席无电话授权、S6 有授权无坐席 |
| 线路 | L1 主（`MOCK`，健康）、L2 备（`GENERIC_HTTP`+stub）、L3（stub 可置故障）、L4（归属 T2） |
| 号码 | L1：`02158880001`（默认）、`02158880002`；L2：`02158880003` |
| 费率 | R0 平台通用 `unit_price=0.12/min, min_bill_sec=30, priority=0`；R1 T1 专属 `0.10, priority=10`；R2 夜间 `22:00-06:00, priority=20` |
| 任务 | TK1 100 条（含 3 条受限、5 条重复号码，`assign_mode=AUTO/LOAD_BALANCE`）；TK2 500 条用于并发与进度；TK3 `retry_max=2, retry_interval_sec=1800, retry_only_unreached=1` |
| 账单 | 已出账且 `PAID` 的历史月一份（验证不重算） |

### 4.3 环境搭建步骤（可执行时）

1. 建库：`01_create_database.sql` → `02_schema.sql` → `05~10` 增量脚本 → **`12_line_capability.sql`（待产出）** → 校验 `04_verify.sql`。
2. 配置 `application-local.yml`：MySQL/Redis/ERP 地址；确认 `line.routing.enabled=false`、`line.probe.enabled=false`、`line.billing.step=6`（灰度令）。
3. 启动后端：`java -jar` 或 IDE，确认 `/api/wh/call/platform` 返回 `type=MOCK`。
4. 启动线路 stub：提供 `/probe`（可切换 200/500/超时）与 `/cdr` 回调触发。
5. 启动前端 `npm run dev`，用 T1 管理员与坐席账号各登录一次。
6. 灌入 4.2 数据，记录各 ID 到测试数据快照表。

### 4.4 环境依赖风险

| 风险 | 影响 | 应对 |
|---|---|---|
| `12_line_capability.sql` 未产出 | 线路全部用例无法执行 | 提测前以「DDL 评审通过」为准入条件 |
| 无真实线路商账号/号码 | 无法验证真实拨测、CDR、真实金额 | 用 stub 验证逻辑；真实部分列「未验证」，不判通过 |
| CDR 回调仍被登录拦截（R3） | 回调类用例不可达 | P4 前必须先修，否则健康统计与计费不可信（03 §4.4 已列为前置） |
| 定时任务无登录态 | 跨租户读写风险 | 验证 `bind/clear`，并用 T1/T2 交叉断言 |
| 时间相关阈值 | 用例等待不可接受 | 改库字段或注入 Clock，测试方案中显式声明 |

---

## 5. 用例正文

> 说明：`方式` 列 `U`=单元测试、`A`=接口自动化、`M`=手工/UI、`E`=环境演练。
> `优先级`：P0 阻断（资金/安全/隔离/核心不可用）、P1 主流程、P2 边界异常、P3 体验。
> 当前状态：线路/计费/任务引擎/坐席字段相关用例在基线 `dab9dff` 上均为 **BLOCKED（待实现）**；标「现状可回归」的可立即执行。

### 5.1 线路档案与归属（P1）

| ID | 场景 | 前置条件 | 步骤 | 预期结果 | 优先级 | 验收点 | 方式 |
|---|---|---|---|---|---|---|---|
| LN-A01 | 新增线路成功 | 平台管理员登录；账号 A1（provider=ALI_CCC）存在且启用 | ①调 `POST /wh/platform/line/save` 传必填字段与 2 个号码（含 1 默认）②查 `GET /{id}` | ①返回成功且 id 为字符串 ②`wh_line` 落 1 条、`wh_line_number` 落 2 条且仅 1 条 `is_default=1` ③详情聚合号码/健康/费率/组 | P0 | AC-LN-01/03 | A |
| LN-A02 | 编码唯一冲突 | 已存在 `line_code=SH-TEL-01` | ①再次新增同编码 ②尝试新增大小写/空格变体 | ①返回明确「编码已存在」 ②按库排序规则 `utf8mb4_0900_ai_ci` 判定为冲突并拒绝 | P1 | AC-LN-01 | A |
| LN-A03 | provider 与账号不一致 | 账号 A1 为 ALI_CCC | 新增线路传 `provider=TENCENT_TCCC` | 拒绝并提示不一致，不落库 | P1 | AC-LN-01 | A |
| LN-A04 | 跨租户主备组 | 组 G1 属 T2 | T1 新增线路时传 `groupId=G1` | 拒绝，提示组与租户不一致 | P0 | AC-LN-02 | A |
| LN-A05 | 默认外显多个 | 账号与组数据就绪 | `numbers` 传 2 条 `isDefault=1` | 拒绝并提示「默认外显最多 1 个」 | P1 | AC-LN-03 | A |
| LN-A06 | 编辑线路 | 已有线路 L1 | ①修改名称/并发/归属人，`access_secret` 传空 ②查详情 | ①保存成功 ②密钥保持原值未被清空 ③`update_time` 更新 | P1 | AC-LN-01 | A |
| LN-A07 | 密钥脱敏 | L1 关联账号已有密钥 | 调列表与详情接口 | `access_secret` 与 `protocolJson` 中 secret 均返回 `******`，任何接口不出现明文 | P0 | 安全（03 §3.1） | A |
| LN-A08 | 列表筛选 | 存在多租户、多状态、多健康态线路 | 按 tenantId/status/state/groupId/keyword 分别与组合查询 | 结果集与组合条件一致，分页 `total/list` 正确 | P1 | AC-LN-02 | A |
| LN-A09 | 雪花 ID 精度 | 存在 id > 2^53 的线路 | 调列表接口，用 JS `JSON.parse` 校验 | `id/tenantId/accountId/groupId/ownerUserId` 均为字符串，无精度丢失 | P1 | 架构 R18 | A |
| LN-A10 | 停用主线路保护 | L1 为组内唯一主、无备线 | 调 `POST /line/status` 置 0 | 拒绝并提示「请先切换或补充备线」，`status` 不变 | P0 | AC-LN-07 | A |
| LN-A11 | 删除被绑定线路 | L1 已绑定坐席 S1 与任务 TK1 | 调 `/line/delete` | 拒绝，返回绑定清单（类型+ID+名称），线路未被逻辑删除 | P1 | AC-LN-01 | A |
| LN-A12 | 删除后编码复用 | L1 已逻辑删除 | 用同 `line_code` 新增 | 允许新增（唯一键含 `delete_flag`），旧记录仍保留 | P2 | DDL 约定 | A |
| LN-A13 | 租户隔离 | T1/T2 各有线路 | T1 账号查询列表、详情、按 id 直查 T2 线路 | 列表不含 T2；直查 T2 id 返回无权限/空，不泄露字段 | P0 | AC-LN-02 | A |
| LN-A14 | 平台管理员校验 | 普通租户管理员（非白名单、角色未开运营） | 调用任一 `/wh/platform/line/**` 写接口 | 返回无权限，数据不变；仅前端隐藏菜单不算通过 | P0 | 03 §3.1 | A |
| LN-A15 | 详情聚合完整性 | L1 有号码/费率/健康/组 | 调 `GET /line/{id}` | 返回含号码列表、健康快照、费率摘要、组信息；缺失子项返回空数组而非报错 | P2 | AC-LN-01 | A |

### 5.2 号码池（P1）

| ID | 场景 | 前置条件 | 步骤 | 预期结果 | 优先级 | 验收点 | 方式 |
|---|---|---|---|---|---|---|---|
| LN-B01 | 批量新增号码 | L1 存在 | 传 `phoneNos:[3 个]` 新增 | 3 条全部落库，`line_id` 正确，状态默认可用 | P1 | AC-LN-03 | A |
| LN-B02 | 号码全局唯一 | `02158880001` 已属 L1 | 给 L2 新增同号码 | 拒绝并提示已被占用（含占用线路），不落库 | P1 | AC-LN-03 | A |
| LN-B03 | 默认外显唯一 | L1 已有默认号码 | 将另一号码设为默认 | 原默认自动取消，库内该线路仅 1 条 `is_default=1` | P1 | AC-LN-03 | A |
| LN-B04 | 删除默认号码 | L1 默认号码 N1 | 调 `/number/delete` 删 N1 | 拒绝并提示先切换默认；改默认后可删 | P2 | AC-LN-03 | A |
| LN-B05 | 停用号码不参与外显 | N2 置 `status=0` | ①发起外呼选 L1 ②查选路结果 | 不使用 N2 作为外显；若为线路唯一号码则该线路不可选并给提示 | P1 | AC-LN-09 | A |

### 5.3 线路成本费率（P1/P4）

| ID | 场景 | 前置条件 | 步骤 | 预期结果 | 优先级 | 验收点 | 方式 |
|---|---|---|---|---|---|---|---|
| LN-C01 | 新增费率 | L1 存在 | 新增 `bill_unit=SLICE6, bill_step=6, unit_price=0.08, min_bill_sec=30` | 保存成功；`bill_step` 只接受 6，传 60 被拒绝或强制纠正为 6 并有提示 | P1 | AC-LN-04 | A |
| LN-C02 | 租户专属覆盖通用 | 同时存在 R0（tenant=0）与 R1（tenant=T1） | 以 T1 话单解析费率 | 命中 R1；以 T2 话单解析命中 R0 | P0 | AC-BL-05 | U/A |
| LN-C03 | priority 优先 | 同租户两条同生效日费率 priority=10/20 | 解析费率 | 命中 priority=20 | P1 | AC-BL-05 | U |
| LN-C04 | 生效区间 | R1 `effective_from` 为明天 | 今天解析 / 改库到明天再解析 | 今天不命中 R1（回落 R0）；到期日命中 | P1 | AC-BL-05 | U |
| LN-C05 | 命中快照 | 话单走 L1 且命中 R1 | 产生一条 usage | `line_rate_id=R1`、`line_unit_price=0.10`，后续改费率不影响该条 | P0 | AC-BL-04 | A |
| LN-C06 | 未命中费率 | L3 无任何费率 | 产生 L3 话单并落账 | `line_rate_id=NULL`、`line_cost=0`，打 WARN 并进入「待补价」清单，**不阻塞出账** | P1 | AC-BL-04 | A |
| LN-C07 | 跨零点时段 | 费率 `time_from=22:00, time_to=06:00` | 分别用 23:00、05:59、06:00、21:59 起始时间解析 | 23:00 与 05:59 命中；06:00 与 21:59 不命中 | P1 | AC-BL-06 | U |
| LN-C08 | 费率变更审计 | R1 已存在 | 修改单价后保存 | 写 `wh_line_event(event_type=RATE_CHANGE)`，含操作人、前后值或原因 | P2 | DDL 约定 | A |
| LN-C09 | 成本不对租户暴露 | T1 坐席登录 | 调 `GET /wh/line/my` 与工作台接口 | 不返回 `unit_price/line_cost` 等成本字段 | P0 | 03 §3.9 | A |

### 5.4 拨测（P2）

| ID | 场景 | 前置条件 | 步骤 | 预期结果 | 优先级 | 验收点 | 方式 |
|---|---|---|---|---|---|---|---|
| LN-D01 | 手动 TCP 拨测成功 | stub 端口可连；L2 `protocolJson.endpoint` 指向该端口 | 调 `POST /line/probe` `probeType=TCP` | 返回 `SUCCESS` 与 `rttMs`；`wh_line_probe` 落 1 条，`wh_line_health.last_probe_time` 更新 | P1 | AC-LN-05 | A |
| LN-D02 | 拨测失败 | 关闭 stub 端口 | 同上报测 | 返回 `FAIL` 与 `errorCode/errorMsg`；probe 落库；健康计数 `consecutive_fail+1` | P1 | AC-LN-05/06 | A |
| LN-D03 | 批量拨测并发上限 | 12 条线路，配置并发 8 | 一次批量拨测 12 条 | 全部返回结果；同时执行数 ≤8（看日志/耗时），无 429/限流错误 | P2 | 03 §4.1 | A |
| LN-D04 | HTTP 拨测校验业务码 | stub 返回 200 但业务码错误 | `probeType=HTTP` 拨测 | 判 FAIL 并记录业务错误码（不能只看 HTTP 200） | P1 | AC-LN-05 | A |
| LN-D05 | TEST_CALL 开关保护 | `line.probe.testCall.enabled=false` | 传 `probeType=TEST_CALL` 与 `testPhone` | 拒绝并提示开关未开启；开启后允许并发起试呼 | P0 | 03 §3.5 | A |
| LN-D06 | TEST_CALL 异步占位 | 开关开启，stub 不即时回调 | 发起试呼 | 先落 `remark=WAITING_CDR` 占位并立即返回，不阻塞线程；回调按 `probe_no` 更新为最终结果 | P1 | 03 §4.1 | A |
| LN-D07 | 试呼费用隔离 | 试呼产生成本 | 查 usage 与 probe | 仅 `wh_line_probe.cost>0`，`wh_billing_usage` 无对应记录 | P0 | AC-BL-12 | A |
| LN-D08 | 巡检配置生效 | 已登录管理员 | 改巡检间隔为 30s 保存 | 被拒或强制到最小 60s；保存 300s 时 Job 按 300s 周期执行 | P2 | 03 §4.2 | M/A |

### 5.5 健康检查与状态机（P2）

| ID | 场景 | 前置条件 | 步骤 | 预期结果 | 优先级 | 验收点 | 方式 |
|---|---|---|---|---|---|---|---|
| LN-E01 | 首次成功 | 新线路 `state=UNKNOWN` | 执行 1 次成功拨测 | 迁移 `UNKNOWN→HEALTHY`，写 `wh_line_event(STATE_CHANGE)`，`state_change_time` 更新 | P1 | AC-LN-06 | U/A |
| LN-E02 | 连续失败 3 次 | `HEALTHY` | 连续 3 次失败拨测 | 迁移 `DEGRADED`；`consecutive_fail=3`；仅 1 条事件 | P1 | AC-LN-06 | U |
| LN-E03 | 连续失败 5 次 | `DEGRADED` | 再失败 2 次 | 迁移 `OFFLINE`；`consecutive_fail=5` | P1 | AC-LN-06 | U |
| LN-E04 | 窗口失败率 | 最近 10 次中 5 次失败 | 计算判定 | `fail_rate=50.00`，触发 `DEGRADED`（窗口而非单次） | P1 | AC-LN-06 | U |
| LN-E05 | 心跳超时 | `last_probe_time` 早于 2×巡检间隔 | 触发巡检判定 | 迁移 `OFFLINE`，事件 reason 标明心跳超时 | P1 | AC-LN-06 | U |
| LN-E06 | 恢复中 | `OFFLINE` | 连续 3 次成功 | 迁移 `RECOVERING`，尚未 `HEALTHY` | P1 | AC-LN-06 | U |
| LN-E07 | 稳定后恢复 | `RECOVERING` 且距 `last_fail_time` 已超 `recover_stable_sec` | 再成功 1 次 | 迁移 `HEALTHY`；未满稳定时长时保持 `RECOVERING` | P1 | AC-LN-06 | U |
| LN-E08 | 人工停用 | 线路启用中 | 调 `/line/status` 置 0 | 状态置 `OFFLINE`（manual），不参与选路与切换目标；事件 source=MANUAL | P1 | AC-LN-06 | A |
| LN-E09 | 状态事件幂等 | 已 `DEGRADED` | 再连续失败 1 次（未跨档） | 不重复写 `STATE_CHANGE`（同 `line_id+to_state` 去重） | P2 | 03 §4.2 | U |
| LN-E10 | 巡检租户绑定 | 定时任务触发 | 查看 SQL 日志与跨租户数据 | 执行前 `bind(tenantId,orgId)`、finally `clear()`；无登录态下不出现全表可见 | P0 | AC-LN-13 | E/M |
| LN-E11 | 健康总览汇总 | 12 条线路：10 健康/1 降级/1 离线 | 调 `POST /line/health/page` | `summary.total=12, healthy=10, degraded=1, offline=1`，明细与列表一致 | P2 | AC-LN-05 | A |
| LN-E12 | 停端口验收场景 | L3 健康中，巡检间隔调为 60s | ①停止探活端口 ②等待 ≤5 分钟 ③恢复端口并等待 | ①5 分钟内变 `OFFLINE` ②恢复后按 E06/E07 自动回 `HEALTHY` ③全过程事件可追溯 | P1 | 03 §6 P2 验收 | E |

### 5.6 主备切换与回切（P3）

| ID | 场景 | 前置条件 | 步骤 | 预期结果 | 优先级 | 验收点 | 方式 |
|---|---|---|---|---|---|---|---|
| LN-F01 | 手动切主 | 组 G1：L1 主、L2 备，均健康 | 调 `/line/switch` 指定 L2 并填原因 | `G1.active_line_id=L2`；写事件 `SWITCH/MANUAL`，含 from/to/reason/operator/time | P1 | AC-LN-07 | A |
| LN-F02 | 目标非健康 | L2 `DEGRADED` | 切到 L2 | 拒绝并提示「目标非健康」；`active_line_id` 不变 | P1 | AC-LN-07 | A |
| LN-F03 | 目标不属于组 | L4 不在 G1 | 切到 L4 | 拒绝并提示不属于该组 | P2 | AC-LN-07 | A |
| LN-F04 | 目标已停用 | L2 `status=0` | 切到 L2 | 拒绝并提示已停用 | P2 | AC-LN-07 | A |
| LN-F05 | 冷却期 | 刚切换 10s，`switch_cooldown_sec=60` | 再次切换 | 拒绝并提示冷却中剩余时间；库内 `active_line_id` 不变 | P1 | AC-LN-08 | A |
| LN-F06 | 自动切备 | G1 `failover_mode=AUTO`；L1 主变 `DEGRADED`；L2 健康；冷却已过 | 触发巡检 | 自动切到 L2，事件 `SWITCH/SYSTEM`，reason 含原主状态 | P0 | AC-LN-07 | E/A |
| LN-F07 | 无可切备线 | 主 `OFFLINE`，唯一备线也 `OFFLINE` | 触发巡检 | 仅告警，不切换；`active_line_id` 不变；不得切到坏线 | P0 | 03 §4.3 | A |
| LN-F08 | 并发切换 | 两个请求同时切同一组 | 并发调用 `/line/switch` | 仅 1 次生效；另 1 次失败并记录 `reason=CONCURRENT`；无脏写 | P1 | 03 §4.3 | A |
| LN-F09 | 手动回切条件 | 原主 L1 已 `HEALTHY` 且 `consecutive_success≥recover_threshold` | 调 `/line/failback` | 回到 L1，写 `FAILBACK`；条件不满足时拒绝 | P1 | AC-LN-08 | A |
| LN-F10 | 自动回切防抖 | `failback_mode=AUTO`；L1 刚恢复但未满 `recover_stable_sec` | 触发巡检 | 不回切；满足稳定时长且过冷却后才回切 | P1 | AC-LN-08 | U |
| LN-F11 | 切换对新通话生效 | 组已切到 L2 | ①切换后新发起外呼 ②切换前已在通话中的话单结束 | ①新话单 `line_id=L2` ②在途话单仍记 L1，不被改写 | P0 | AC-LN-12 | E/A |
| LN-F12 | 审计可追溯 | 发生多次切换 | 调组详情/事件时间线 | 按时间倒序返回 from/to/reason/source/operator，字段完整可对账 | P2 | AC-LN-07 | A |

### 5.7 选路与拨号衔接（P4）

| ID | 场景 | 前置条件 | 步骤 | 预期结果 | 优先级 | 验收点 | 方式 |
|---|---|---|---|---|---|---|---|
| LN-G01 | 显式线路优先 | 坐席绑定 L1，请求传 `line_id=L2`（授权范围内） | 发起外呼 | 走 L2；`route_mode=BOUND`；话单 `line_id=L2` | P0 | AC-LN-09 | A |
| LN-G02 | 坐席绑定 | S1 绑 L1，无其它绑定 | 发起外呼 | 走 L1，`route_mode=BOUND` | P1 | AC-LN-09 | A |
| LN-G03 | 组织绑定 | S1 无坐席绑定，其组织绑 L2 | 发起外呼 | 走 L2；坐席绑定存在时以坐席为准 | P1 | AC-LN-09 | A |
| LN-G04 | 任务绑定 | 任务 TK1 绑 L1，坐席无绑定 | 从任务名单发起 | 走 L1；`route_mode=BOUND` | P1 | AC-LN-09 | A |
| LN-G05 | 组绑定透明 | 坐席绑组 G1，`active_line_id=L2` | 发起外呼 | 走 L2；切主后下一次自动走新 active | P0 | AC-LN-07 | A |
| LN-G06 | 无绑定兜底 | 无任何线路绑定数据 | 发起外呼 | 走旧 `WhPlatformResolver`（应用→租户 config→全局 config→MOCK），不报错 | P0 | AC-LN-10 | A |
| LN-G07 | 开关关闭回退 | 已配置线路但 `line.routing.enabled=false` | 发起外呼 | 全部走旧解析；线路管理页仍可读；置 true 后立即生效无需发版 | P0 | AC-LN-10 | A |
| LN-G08 | OFFLINE 拒拨 | 目标 L1 `OFFLINE` | 发起外呼 | 拒绝并提示「线路不可用，已切至 XX」（有备线时给替代线路） | P0 | AC-LN-11 | A |
| LN-G09 | DEGRADED 放行打标 | L1 `DEGRADED` | 发起外呼 | 允许呼出；话单或日志打降级标记，便于事后筛选 | P1 | AC-LN-11 | A |
| LN-G10 | 线路快照落库 | 正常外呼 | 查 `wh_call_record` | `line_id/line_code/route_mode` 均有值；`platform_type` 仍按 provider 写（旧字段语义不变） | P0 | AC-LN-12 | A |
| LN-G11 | CDR 不覆盖线路 | 话单已落 `line_id=L1`，CDR 带不同线路标识 | 触发 `/wh/call/cdr-callback` | 仍为 L1；仅回填时长/状态/录音；不得按回调改写线路 | P0 | AC-LN-12 | A |
| LN-G12 | 并发上限 | L1 `concurrency_limit=2`，已有 2 通进行中 | 发起第 3 通 | 拒绝或延后（按契约），不产生失败话单；并发释放后可呼 | P1 | AC-LN-14 | A |
| LN-G13 | QPS 上限 | L1 `qps_limit=1` | 1 秒内连续发起 3 通 | 超限请求被限流并给明确提示，不静默失败 | P2 | AC-LN-14 | A |
| LN-G14 | 工作台可用线路 | S1 被授权 L1/L2，未授权 L3 | 调 `GET /wh/line/my` | 仅返回 L1/L2，含状态、默认外显、是否当前；无成本字段 | P0 | AC-LN-09/03 §3.9 | A |
| LN-G15 | 工作台切线路越权 | S1 未授权 L3 | 调 `/wh/line/select` 选 L3；再选 OFFLINE 的 L2 | ①越权拒绝 ②OFFLINE 拒绝；均不改当前线路 | P0 | 03 §3.9 | A |

### 5.8 任务执行闭环（依据 04 契约）

> 接口取自 04 §2（T1–T14），错误码 4701 不存在 / 4702 状态不允许 / 4703 无权限 / 4704 并发冲突 / 4705 无可拨打或达并发上限 / 4706 功能未开启。所有状态流转必须写 `wh_task_dispatch_log`。基线代码尚未实现执行期能力，本组当前为 BLOCKED。

| ID | 场景 | 前置条件 | 步骤 | 预期结果 | 优先级 | 验收点 | 接口 | 方式 |
|---|---|---|---|---|---|---|---|---|
| TK-01 | 创建任务成功 | S1 已授权；名单 100 条 | 传任务字段与名单创建 | 任务 `PENDING`，`task_no` 唯一，`total_count=100`，名单均 `PENDING` | P0 | AC-TK-01 | `/wh/task/create` | A |
| TK-02 | 名单为空拒绝 | 无名单 | 创建任务 | 返回 4602「名单不能为空」，不落任务 | P1 | AC-TK-01 | `/wh/task/create` | A |
| TK-03 | 导入去重与剔除受限 | 名单含 5 条重复、3 条受限号码 | 先预览再创建 | 去重后 172 条可呼；3 条标「受限剔除」；总数与预览一致 | P1 | AC-TK-01 | `/wh/task/import/preview` | A |
| TK-04 | 未授权坐席不可建单 | S4 未开通电话授权 | 指定 S4 为负责人创建 | 返回 4603 并提示先授权 | P0 | AC-TK-01 | `/wh/task/create` | A |
| TK-05 | 暂停（两种前置态） | 任务 A 为 `PENDING`、任务 B 为 `DIALING` | 分别调暂停并带 `reason` | 均为 `PAUSED`；`paused_time/pause_reason` 落库；写 `PAUSE` 日志 | P0 | AC-TK-02/13 | `POST /wh/task/pause/{id}` | A |
| TK-06 | 继续 | 任务 `PAUSED`，已拨 35/100 | 调继续 | 回到 `PENDING`；`next_dispatch_time=now`；可立即领取；进度仍 35/100 | P0 | AC-TK-02 | `POST /wh/task/resume/{id}` | A |
| TK-07 | 暂停幂等与非法态 | 任务分别为 `PAUSED`、`CLOSED`、`DONE`、`PENDING` | ①对 PAUSED 重复暂停 ②对 CLOSED 暂停 ③对 PENDING/DONE 继续 ④对 CLOSED 关闭 | ①幂等返回当前态 ②③返回 4702 且状态不变 ④幂等 | P1 | AC-TK-02 | T1/T2/T3 | A |
| TK-08 | 暂停后停止派单 | 任务 `PAUSED` | ①坐席调 T7 领取 ②查 T12 | ①返回 4705「当前没有可拨打的名单」 ②`status=PAUSED`，`pending` 不再下降 | P0 | AC-TK-02 | `POST /wh/task/pick`、`GET /wh/task/{id}/progress` | A |
| TK-09 | 在途通话不受暂停影响 | 任务 `DIALING` 且有 1 通通话中 | 暂停后让通话正常结束并回调 | 通话正常落 `CONNECTED/UNREACHED`；任务仍 `PAUSED`；不重新派单 | P0 | AC-TK-02 | T1 + `/wh/call/end` | A |
| TK-10 | LOAD_BALANCE 分配 | 3 个在线坐席；200 条未分配；`batchSize=200` | T5 `mode=AUTO, strategy=LOAD_BALANCE` | 分得 67/67/66，合计 200；`unassignedRemain` 正确；写 `ASSIGN` 日志 | P0 | AC-TK-03/13 | `POST /wh/task/assign` | A |
| TK-11 | ROUND_ROBIN 分配 | 3 个坐席按 `userIds` 顺序提交 | T5 `strategy=ROUND_ROBIN` | 按顺序循环发牌，忽略当前负载；数量差 ≤1 | P1 | AC-TK-03 | `POST /wh/task/assign` | A |
| TK-12 | 分配预览不落库 | 同 TK-10 数据 | T6 预览后查库 | 返回预期分配明细；`assign_user_id` 仍为空，`pending_count` 不变 | P2 | AC-TK-03 | `POST /wh/task/assign/preview` | A |
| TK-13 | SKILL 匹配与回落 | S1 电销一组、S2 客服组；任务主技能组=电销一组 | T5 `strategy=SKILL`；再删空任务技能组重试 | ①仅 S1 获得名单 ②无匹配时回落 `LOAD_BALANCE` 并在日志标明 | P0 | AC-TK-03/AC-ST-02 | `POST /wh/task/assign` | A |
| TK-14 | 分配并发冲突 | 两请求持同一 `version` 并发 T5 | 并发调用 | 一方成功；另一方返回 4704「并发冲突，请重试」；无重复分配 | P1 | AC-TK-03 | `POST /wh/task/assign` | A |
| TK-15 | T7 原子领取无重复 | 10 个在线坐席；100 条可拨 | 10 坐席并发 T7 各领取 10 次 | 无重复 `customerId`；每人拿到不同名单；总领取数=可拨数 | P0 | AC-TK-04 | `POST /wh/task/pick` | A |
| TK-16 | 领取锁 2 分钟释放 | S1 领取后不回调、不操作 | 等 >2 分钟由 S2 领取同一条 | 锁自动释放，S2 可领到；日志含原锁与释放 | P1 | AC-TK-04 | `POST /wh/task/pick` | A |
| TK-17 | 并发上限拦截领取 | S1 `max_concurrent=1` 且已有 1 通 `TALKING` | S1 调 T7 | 返回 4705 并提示「已达并发上限」；不产生新派单 | P0 | AC-TK-04/AC-ST-03 | `POST /wh/task/pick` | A |
| TK-18 | 重试闭环 | `retry_max=2, retry_interval_sec=1800, retry_only_unreached=1` | 首次 `UNREACHED` → 等扫描 → 第 3 次仍失败 | `next_retry_time=last_attempt+1800`；扫描后重置 `PENDING`；`attempt_count` 递增；第 3 次后 `UNREACHED` 且 `next_retry_time=NULL` | P1 | AC-TK-05 | `POST /wh/task/{id}/retry`、`/wh/task/retry/scan` | A |
| TK-19 | 手动重试立即可拨 | 名单 `UNREACHED` 且未到间隔 | T9 `scope=IDS` | 立即 `PENDING`（`next_retry_time=now`）；返回 `requeued/skipped` 计数 | P1 | AC-TK-05 | `POST /wh/task/{id}/retry` | A |
| TK-20 | 重试范围与上限 | `retry_only_unreached=0`；名单含 INVALID/BUSY/已接通/达上限 | T9 `scope=FILTER` | 含 INVALID/BUSY；已接通与达上限跳过并计入 `skippedReason` | P2 | AC-TK-05 | `POST /wh/task/{id}/retry`、`/retry/policy` | A |
| TK-21 | 进度恒等式 | 任务 500 条，各状态均有分布 | 调 T12 | `total=pending+dialing+connected+unreached`；与库内 `GROUP BY dial_status` 完全一致 | P0 | AC-TK-06 | `GET /wh/task/{id}/progress` | A |
| TK-22 | 进度口径公式 | 同上 | 核对 `connectRate/callRate/retryPending/estimateFinishMinutes` | `connectRate=connected/(connected+unreached)×100`；`callRate=(connected+unreached)/total×100`；`retryPending` 仅计 `next_retry_time>now`；预计完成=待拨/近 30 分钟均速（下限 1） | P1 | AC-TK-06 | `GET /wh/task/{id}/progress` | A |
| TK-23 | 批量进度与趋势 | 多任务、已有历史快照 | T13 批量；T14 趋势 | T13 与逐个 T12 一致且无 N+1；T14 按 `snap_time` 升序返回且 `uk_snap` 不冲突 | P2 | AC-TK-06 | `POST /wh/task/progress/batch`、`GET /wh/task/{id}/progress/trend` | A |
| TK-24 | 完成判定 | 全部名单进入终态 | 等调度后查 T12 并调 T7 | 任务 `DONE`；`pending=0`；T7 返回 4705；不再产生分配 | P0 | AC-TK-06 | T12/T7 | A |
| TK-25 | 指定线路不健康挂起 | 任务 `line_id=L1`，L1 `OFFLINE` | 触发派单 | 任务挂起 `PENDING` 并标红原因，不整批打空；线路恢复后可继续 | P0 | AC-TK-07 | 派单前置校验（03 §4.6） | A |
| TK-26 | 线路并发超限延后 | L1 `concurrency_limit` 已满 | 触发派单 | 名单延后（`next_dispatch_time` 顺延），不置失败；释放后继续 | P1 | AC-TK-08 | 派单前置校验（03 §4.6） | A |
| TK-27 | 通话记录回挂任务 | 从任务名单发起并结束一通 | 查 `wh_call_record` 与记录页 | `task_id/task_name` 有值；记录页「所属任务」列正确（G1） | P0 | AC-TK-10 | `/wh/call/start`、`/wh/call/end` | A |
| TK-28 | 越权与跨租户 | 非归属坐席且非主管；T2 的 `taskId` | 调 T1/T5；用 T1 查 T2 任务 | 均返回 4703；跨租户返回 4701，不泄露任务是否存在 | P0 | AC-TK-09 | T1/T5 | A |
| TK-29 | 功能开关关闭 | `task.loop.enabled=false` | 调 T1/T2/T5/T7/T9 | 均返回 4706「功能未开启」；前端隐藏暂停/分配/重试入口 | P1 | AC-TK-11 | T1/T2/T5/T7/T9 | A/M |
| TK-30 | 编辑名单进度归零 | 任务已拨 30 条 | 修改号码集合后保存 | 旧名单逻辑删除、新名单重建，`called/connected` 归零（现状行为，需产品确认） | P2 | AC-TK-01 | `/wh/task/update` | A |
| TK-31 | 性能 | 单任务 5 万名单 | T12 连续 50 次；T7 连续 100 次 | T12 P95<300ms；T7 P95<150ms（走 `idx_customer_pick`） | P2 | AC-TK-12 | T12/T7 | A |

### 5.9 坐席授权（依据 05 契约）

> 接口取自 05 §2：企业端 `/wh/tenant/seat/**`（S/K/Z4–Z7）、坐席本人 `/wh/seat/self/**`（Z1–Z3）、平台端 `/wh/platform/seat/**`。错误码 4801 参数或配额 / 4802 状态非法 / 4803 通话中禁止操作；越权 403，跨租户 404 语义。

| ID | 场景 | 前置条件 | 步骤 | 预期结果 | 优先级 | 验收点 | 接口 | 方式 |
|---|---|---|---|---|---|---|---|---|
| ST-01 | 新增坐席自动生成坐席号 | T1 管理员；应用 A 的 `seat_no_prefix=A`，尚无坐席 | S3 新建 S1，不传 `seatNo`，不传 `maxConcurrent` | 成功；`seat_no=A001`；`max_concurrent=1`；`status=ENABLED`；`work_status=OFFLINE` | P0 | AC-ST-01/06 | `POST /wh/tenant/seat/save` | A |
| ST-02 | 坐席号格式校验 | 同上 | 依次传中文、33 位、1 位、`A_001` | 前三者拒绝并提示格式；`A_001` 通过 | P1 | AC-ST-01 | `POST /wh/tenant/seat/save` | A |
| ST-03 | 坐席号租户内唯一 | T1 已有 `A001` | ①T1 给 S2 也配 `A001` ②T2 配 `A001` | ①返回 4801「坐席号已存在」 ②跨租户允许 | P0 | AC-ST-01 | `POST /wh/tenant/seat/save` | A |
| ST-04 | 一员工一坐席 | S1 已有坐席 `A001` | 再为 S1 新建坐席 | 拒绝（`uk_seat_user`），提示「该员工已有坐席 A001」 | P0 | AC-ST-01 | `POST /wh/tenant/seat/save` | A |
| ST-05 | 坐席号不可直接改 | S1 坐席 `A001` | ①S4 传不同 `seatNo` ②走 S7 改号 | ①忽略或拒绝 ②改号成功并写 `wh_operation_audit` | P1 | AC-ST-01 | `POST /wh/tenant/seat/update`、`/changeNo` | A |
| ST-06 | 改号不断链 | S1 有历史通话 | S7 由 `A001` 改为 `A009` 后查历史话单 | 历史话单坐席号快照不变；后续通话使用 `A009` | P1 | AC-ST-01 | `POST /wh/tenant/seat/changeNo` | A |
| ST-07 | maxConcurrent 边界 | 坐席数据就绪 | 依次传 0、11、1、10 | 0 与 11 拒绝（4801）；1 与 10 通过 | P1 | AC-ST-03 | S3/S4 | A |
| ST-08 | 配额上限 | 应用 `seat_quota=4`，已启用 4 个坐席 | 建第 5 个坐席 | 返回 4801「坐席配额不足（已用 4/4）」；停用 1 个后可建 | P0 | AC-ST-05 | `POST /wh/tenant/seat/save` | A |
| ST-09 | 技能组 CRUD 与关联保护 | 存在技能组 G1，且已绑定坐席 | ①新增 G2 ②删除 G1 | ①成功 ②拒绝并返回关联坐席清单 | P1 | AC-ST-02 | K1–K3 | A |
| ST-10 | 批量绑定技能组 | S1/S2 存在；G1/G2 同租户 | K4 覆盖式绑定（指定 1 个主技能组）；再传他租户 `skillGroupId` | `updated=2`；每坐席 `isPrimary` 至多 1；跨租户被拒 | P1 | AC-ST-02 | `POST /wh/tenant/seat/skill/bind` | A |
| ST-11 | 技能等级优先 | S1 属 G1 level=5，S2 属 G1 level=3 | T5 `strategy=SKILL` 分配 | level 高者优先获得名单 | P1 | AC-ST-02 | `POST /wh/task/assign` | A |
| ST-12 | 技能组透传与回退 | S1 主技能组 `provider_skill_id=SID1`；config 有 `SID0` | ①拨号抓包 ②删除坐席技能组后再拨 | ①请求带 `SID1` ②回退 `SID0`，行为与现状一致 | P1 | AC-ST-02 | `/wh/call/start` | A |
| ST-13 | 存量电话授权幂等补建 | 10 条 `auth_status=1` 的 `wh_phone_auth`，均无 `wh_seat` | 执行补建脚本 2 次；查 `wh_seat` 与 `wh_phone_auth.seat_id` | 首次生成 10 个坐席（`seat_no=前缀+序号`）并回填 `seat_id`，`max_concurrent=1`；第二次新增 0、已有坐席号不被覆盖 | P0 | AC-ST-06 | 补建脚本 | A |
| ST-14 | 坐席号并发生成 | 同应用下并发新建 5 个坐席 | 并发调 S3 | 生成 `A001`–`A005` 无重复；失败方返回明确错误而非唯一键异常 | P0 | AC-ST-01 | `POST /wh/tenant/seat/save` | A |
| ST-15 | 坐席上线 | S1 `OFFLINE` | Z1 `state=IDLE` | 转 `IDLE`；`state_time` 更新；`wh_seat_state_log` 新增 1 条 | P0 | AC-ST-04 | `POST /wh/seat/self/state` | A |
| ST-16 | 非法状态流转 | S1 `TALKING` | ①Z1 `BREAK` ②Z1 `OFFLINE` ③Z1 非法枚举 | ①②返回 4803「通话中禁止」 ③返回 4802；状态均不变 | P0 | AC-ST-04 | `POST /wh/seat/self/state` | A |
| ST-17 | 完整状态流转与流水 | S1 `IDLE` | 派单→接听→挂断→ACW→提交 | 依次 `RINGING→TALKING→ACW→IDLE`；`wh_seat_state_log` 5 条且时长正确 | P1 | AC-ST-04/07 | Z1/Z2 | A |
| ST-18 | 心跳与超时离线 | S1 在线 | Z2 每 30s；随后停止心跳 90s | 心跳仅更新 `heartbeat_time` 并轻量返回；90s 后 SYSTEM 置 `OFFLINE` 并写 log（`source=SYSTEM`） | P0 | AC-ST-04 | `POST /wh/seat/self/heartbeat` | A |
| ST-19 | 离线心跳不自动上线 | S1 `OFFLINE` | 连续调 Z2 | 保持 `OFFLINE`；必须显式 Z1 `IDLE` 才上线 | P1 | AC-ST-04 | Z2/Z1 | A |
| ST-20 | 班长强制下线 | S1 `TALKING`；班长账号 | ①Z5 不填原因 ②填原因执行 ③普通坐席调 Z5 | ①拒绝 ②状态变更+审计（`source=SUPERVISOR`） ③返回 403 | P1 | AC-ST-04/08 | `POST /wh/tenant/seat/state/force` | A |
| ST-21 | 停用强制下线 | S1 `TALKING` | S5 停用 | 强制下线；`status=DISABLED`；不可拨号、不参与分配；历史通话与费用保留 | P0 | AC-ST-05 | `POST /wh/tenant/seat/status` | A |
| ST-22 | 自动分配只给在线 | 坐席分别为 IDLE/TALKING/BREAK/OFFLINE；均 `ENABLED` | T5 `mode=AUTO` | 仅 IDLE/TALKING 获得名单；BREAK/OFFLINE 为 0；停用坐席永不参与 | P0 | AC-ST-03/AC-TK-03 | `POST /wh/task/assign` | A |
| ST-23 | 有坐席无授权/有授权无坐席 | S5 有坐席无 `phone_auth`；S6 有授权无坐席 | ①S5 拨号 ②`seat.enforce.online=false/true` 下 S6 拨号 | ①拒绝并提示先完成电话授权 ②false 放行（旧行为）、true 拦截 | P0 | AC-ST-10 | `/wh/call/start` | A |
| ST-24 | 状态看板与工时 | 多坐席多状态，已产生历史流水 | 调 Z4/Z6 与 Z7 | 各状态人数与库一致；工时=空闲+通话+小休（±1 个心跳周期） | P2 | AC-ST-07 | `POST /wh/tenant/seat/state/page`、`GET /wh/tenant/seat/statistics`、`/worktime` | A |
| ST-25 | 越权与跨租户 | 普通坐席；T2 的 `seatId` | ①普通坐席调 Z5 ②T1 查 T2 坐席详情 | ①403 ②404 语义，不泄露存在性 | P0 | AC-ST-08 | Z5/S2 | A |
| ST-26 | 性能 | 200 个坐席 | Z4 连续 50 次；Z2 连续 200 次 | 看板 P95<400ms；心跳 P95<50ms | P2 | AC-ST-09 | Z4/Z2 | A |

### 5.10 6 秒计费口径（P4）

**前置统一说明**：`unit_price=0.12` 元/分钟 → 每片 `0.012`；`min_bill_sec=30`；客户单价与线路成本同切片，且**线路商同样按 6 秒结算（单一口径）**；所有断言以 03 §4.5.1 公式为准（不采用原型金额）。

| ID | 场景 | 前置条件 | 步骤 | 预期结果 | 优先级 | 验收点 | 方式 |
|---|---|---|---|---|---|---|---|
| BL-01 | 切片数据驱动 | 命中 R0；状态=接通 | 依次构造时长 0/1/3/29/30/31/60/61/119/120 秒并落账 | 依次为：0→0 片 0.000；1/3/29/30→30s 5 片 0.060；31→6 片 0.072；60→10 片 0.120；61→11 片 0.132；119/120→20 片 0.240 | P0 | AC-BL-01 | U/A |
| BL-02 | 未接通不计费 | 状态 `NO_ANSWER`，时长 0 | 落账 | `billable_sec=0, slices=0, amount=0`，不收最低消费；`BUSY/INVALID` 同 | P0 | AC-BL-02 | U/A |
| BL-03 | 最低计费补足 | 时长 3 秒且接通 | 落账 | `billable_sec=30` 而非 3；金额 0.060 | P0 | AC-BL-01 | U |
| BL-04 | min_charge 取大 | 规则 `min_charge=0.10`，3 秒通话 | 落账 | 金额 0.10（切片 0.06 与最低消费取大） | P1 | AC-BL-03 | U |
| BL-05 | 客户费与成本同切片 | 客户 0.12/min，线路成本 0.08/min，61 秒 | 落账并核对成本 | 客户 11 片 0.132；`line_cost=11×0.008=0.088`；线路商亦按 11 片结算（单一口径）；毛利=0.044 | P0 | AC-BL-04/13 | U/A |
| BL-06 | 费率优先级命中 | R0 通用、R1 租户专属、R2 夜间高 priority | 分别用白天/夜间话单落账 | 白天命中 R1；夜间命中 R2；`line_rate_id` 与单价快照正确 | P1 | AC-BL-05 | U |
| BL-07 | SPLIT 跨时段 | 费率 22:00 起优惠；通话 21:58 起、时长 180 秒 | 落账并核对切片 | 按每片起始时间分别取档，跨点前后的片数与时长为 2:00–22:00 两段；合计等于总片数 | P1 | AC-BL-06 | U |
| BL-08 | FIRST 首片定档 | 同一通话，规则 `cross_period=FIRST` | 落账 | 全部切片按首片时段单价，单价比 SPLIT 场景统一 | P1 | AC-BL-06 | U |
| BL-09 | 幂等 | 同一话单已落账 | 再次调 `charge`（模拟重复回调） | 仅 1 条 usage；返回原金额；`uk_usage_record` 不冲突 | P0 | AC-BL-08 | A |
| BL-10 | 跨月归属 | 12-31 23:58 发起、01-01 00:05 结束 | 落账查 `period/usage_date` | 归 12 月；`usage_date=12-31`；不拆单、不按回调时间归 1 月 | P0 | AC-BL-07 | U/A |
| BL-11 | 迟到 CDR | 12 月账单已 `PAID`，1 月收到 12 月话单回调 | 落账 | 不改原账单；计入 12 月 usage；次月账单 `late_usage_count+1` 并单列「上期补计」 | P0 | AC-BL-07 | A |
| BL-12 | 开关回退 60 秒 | `line.billing.step=60` | 61 秒通话落账 | 按 2 分钟计 0.24；切回 6 后新话单按 6 秒；历史不重算 | P0 | AC-BL-09 | A |
| BL-13 | 账单汇总 | 某月有 N 条 usage | 生成账单 | `total_calls=N`、`total_minutes=ceil(billable_sec/60) 汇总`、`total_line_cost=Σline_cost`，金额与明细一致（允许 1 分钱舍入差） | P0 | AC-BL-10 | A |
| BL-14 | 三方对账 | 有线路商日账单（或双路径自校验） | 按 `line_id+usage_date` 汇总我方/线路商/客户 | 三方均按 6 秒片数比对，无「客户 6 秒、成本 60 秒」口径差；差异 ≤1%，超阈值告警并可下钻 | P1 | AC-BL-11/13 | A/M |
| BL-15 | 历史不重算 | 升级前已有已出账账单 | 升级后重算同账期 | 历史金额不变；仅新话单按新口径 | P0 | AC-BL-09 | A |
| BL-16 | 计费模式回归 | 租户规则为 `SEAT`/`MONTHLY`/`MINUTE_SEAT` | 分别产生通话与生成账单 | 通话费按模式为 0 或正常；坐席费/包月费不受 6 秒切片影响；赠送分钟扣减逻辑不回归 | P1 | AC-BL-10 | A |
| BL-17 | 计费防篡改（安全） | 坐席登录，通话中 | 调 `/wh/call/end` 传 `durationSec=1` 而实际通话 120 秒 | 服务端应以真实 CDR/平台时长结算，不接受客户端任意时长；若当前接受，记 S1 资金风险（见 C4） | P0 | 安全 | A |
| BL-18 | CDR 补正时长 | 已按 0 秒落账，随后 CDR 更正为 61 秒 | 触发回调 | 按契约处理：要么重算（金额变为 0.132），要么明确「以首次为准」并留痕；现状幂等返回原金额（C5），需产品确认 | P1 | AC-BL-08 | A |
| BL-19 | 线路商 6 秒单一口径 | 线路商结算规则为 6 秒；61 秒通话 | 生成成本、对账单与毛利 | 线路成本按 11 片计，不出现 60 秒进位；对账单无「对客 6 秒/对成本 60 秒」双轨差异列；成本与收入可同源核对 | P0 | AC-BL-13 | U/A |

---

## 6. 用例统计与执行分批

| 分组 | 用例数 | P0 | P1 | P2 | 当前可执行 |
|---|---|---|---|---|---|
| 线路档案（LN-A） | 15 | 6 | 7 | 2 | 0（BLOCKED） |
| 号码池（LN-B） | 5 | 0 | 4 | 1 | 0 |
| 费率（LN-C） | 9 | 3 | 5 | 1 | 0 |
| 拨测（LN-D） | 8 | 2 | 4 | 2 | 0 |
| 健康（LN-E） | 12 | 1 | 9 | 2 | 0 |
| 主备（LN-F） | 12 | 3 | 6 | 3 | 0 |
| 选路（LN-G） | 15 | 9 | 5 | 1 | 0 |
| 任务闭环（TK） | 31 | 15 | 11 | 5 | 4（创建/导入/授权/编辑回归） |
| 坐席授权（ST） | 26 | 13 | 11 | 2 | 0（等 `wh_seat*` 与 S/K/Z 接口） |
| 6 秒计费（BL） | 19 | 12 | 7 | 0 | 0 |
| **合计** | **152** | **64** | **69** | **19** | **4** |

执行分批建议（与 03 §6 对齐）：

| 批次 | 触发条件 | 执行用例 |
|---|---|---|
| B0 | 基线即可执行（无需新表/新接口） | TK-01~TK-04、TK-30 |
| B1 | P1 档案/号码/费率/绑定合入 + DDL | LN-A、LN-B、LN-C01~C06、LN-C09 |
| B2 | P2 拨测/健康 Job 合入 | LN-D、LN-E、LN-C07~C08 |
| B3 | P3 主备组合入 | LN-F |
| B4 | P4 选路 + 计费 + R3 修复 | LN-G、BL-01~BL-19、TK-25~TK-27 |
| B5 | 04/05 实现合入（表 + T/S/K/Z 接口） | TK-01~TK-24、TK-28~TK-31、ST-01~ST-26 |

---

## 7. 无法自动化 / 需人工验证的部分

| 类别 | 具体项 | 原因 | 替代手段 |
|---|---|---|---|
| 真实线路商 | 腾讯 TCCC/阿里 CCC 的真实拨测、CDR 推送、错误码字典 | 无生产账号、无可用号码、本沙箱网络不可达 | stub 验证逻辑；真实项记「未验证」 |
| 真实通话 | 通话音质、真实时长、真实录音、运营商侧失败码 | 同上 | MOCK/stub 造数据；不判定通过 |
| 主备真实中断 | 运营商级故障切换时长、通话不中断体验 | 需真实中继与故障注入权限 | 停 stub 端口模拟，仅验证系统侧行为 |
| 线路商账单对账 | 三方金额/分钟比对 | 无厂商账单 | 双路径自校验（逐条重算 vs 切片汇总） |
| 坐席在线状态 | 真实客户端心跳、软电话注册态、浏览器关闭 | 依赖真实客户端与网络 | 手工 + 前端自动化；必要时缩短心跳阈值 |
| 前端交互 | 健康灯颜色、OFFLINE 禁用「设为主线路」、切换二次确认+必填原因、批量拨测进度、删除/停用弹绑定清单 | 视觉与交互 | Playwright + 人工走查 |
| 权限可见性 | 菜单码 `menu.platform.line`、按钮码 `btn.*` 的显隐 | 需真实 ERP 登录态与角色配置 | 手工验证 + 接口越权自动化 |
| 商务影响 | 6 秒口径导致收入下降约 45% 是否调价 | 非技术判定 | 输出差异报告给产品/财务 |
| 定时任务长周期 | 5 分钟巡检、每日 02:00 清理、90 天 TTL | 等待成本高 | 调小间隔 + 改库时间字段；TTL 用造历史数据验证 |

---

## 8. 准入 / 准出标准

### 8.1 准入

1. 03/04/05 三份设计已评审冻结（04/05 已于 2026-12-16 生成并回填本方案）。
2. 线路 `12_line_capability.sql`、任务 `wh_task_dispatch_log`/`wh_task_progress_snapshot` 与 `wh_call_task*` 12 列、坐席 `wh_seat*` 五表与 `wh_phone_auth.seat_id`、`wh_platform_app.seat_no_prefix` 均已在测试库执行并通过校验。
3. 开关默认值正确：`line.routing.enabled=false`、`line.probe.enabled=false`、`line.billing.step=6`、`task.loop.enabled=true`、`seat.enforce.online=false`（或按灰度令）。
4. R3（CDR 回调放行）已修复，否则 P4 不准入。
5. 线路 stub、测试数据（4.2）、平台管理员与两租户账号就绪；存量补建脚本已 dry-run。
6. 开发自测报告与单元测试（健康判定、切片、费率解析、坐席号生成、状态机）通过。

### 8.2 准出

1. **P0 用例 100% 通过**，无 S1 缺陷；无跨租户、资金错账类遗留。
2. P1 通过率 ≥95%，未通过项有明确结论（修复/降级/产品接受）。
3. P2/P3 遗留问题有清单、责任人与计划，不影响本期上线目标。
4. 关键回归通过：存量拨号（开关关）、任务创建/导入、坐席配额、账单生成。
5. 对账差异 ≤1%；线路商 6 秒单一口径已确认；切换前的「历史 60 秒 vs 新 6 秒」差异报告已交付产品/财务。
6. 无法验证项（第 7 节）已书面列明，不以「默认通过」处理。

---

## 9. 风险与待确认（测试视角）

| # | 事项 | 影响 | 建议 |
|---|---|---|---|
| Q1 | ~~04 任务闭环契约缺失~~ **已关闭** | 04 已生成：状态机含 `PAUSED`、4701–4706 错误码、T1–T14 与进度口径公式 | 本方案 TK 组已按契约回填 |
| Q2 | ~~05 坐席授权契约缺失~~ **已关闭** | 05 已生成：`wh_seat`/技能组/状态五表、4801–4803、S/K/Z 接口与 B1–B14 | 本方案 ST 组已按契约回填 |
| Q3 | 原型费用金额与 6 秒口径不自洽（C1） | 无法用原型做金额断言 | 以 03 公式为唯一基准；请产品确认原型为示意 |
| Q4 | `amount` 精度 2 位 vs 6 位中间值（C2） | 逐通累计漂移，可能超 1% 对账阈值 | 建议 `amount` 放宽或新增精确列；至少在对账脚本中以 `slices` 重算 |
| Q5 | 通话状态词表不统一（C3） | 「是否接通」判定歧义，直接影响计费 | 冻结「接通」判定：状态集合 + 时长>0，写入计费口径 |
| Q6 | 客户端可传时长/状态（C4） | 坐席可少计费，资金风险 | 服务端以 CDR 为准；`/wh/call/end` 仅做挂断，不采信客户端时长 |
| Q7 | CDR 补正后不重算（C5） | 迟到/纠错话单金额失真 | 明确「首次为准」或支持幂等重算并留审计 |
| Q8 | 未接通是否收最低消费 | 影响收入与客户争议 | 03 已定「不收」，需产品书面确认 |
| Q9 | ~~6 秒与厂商结算口径双轨~~ **已关闭** | 已定：线路商同按 6 秒结算，成本与收入单一口径，无「对客 6 秒/对成本 60 秒」双轨 | 以 BL-05/BL-14/BL-19 验证同源片数 |
| Q10 | 巡检写入量（100 线路×5 分钟≈1000 万行/年） | 大表膨胀影响查询 | 验证 TTL 清理与索引；压测前先定容量 |
| Q11 | 自动切换震荡 | 审计噪音、通话抖动 | 验证冷却、无可切不切、回切默认 MANUAL 三道闸 |
| Q12 | 任务/坐席新增表与索引的并发风险 | `uk_task_phone` 建索引前有重复数据会失败；坐席号并发生成可能唯一键冲突 | 先 dry-run 清洗；ST-14 专测并发生成；保留 `DROP INDEX` 回退 |
| Q13 | 无 Java/Maven/DB 的沙箱 | 本次无法执行任何用例 | 另备执行环境；本文仅交付方案 |

---

## 10. 交付物与后续动作

| 项 | 状态 |
|---|---|
| 本测试方案（含 152 条用例） | 已交付，v0.2 |
| 04 契约回填任务组 AC 与用例（T1–T14、4701–4706、A1–A12） | **已完成**（TK-01~TK-31） |
| 05 契约回填坐席组 AC 与用例（S/K/Z、4801–4803、B1–B14） | **已完成**（ST-01~ST-26） |
| 已定口径写入（线路商 6 秒单一口径、坐席号前缀+序号、幂等补建、默认并发 1） | **已完成**（§0.5、BL-19、ST-01/13/14） |
| `12_line_capability.sql` 与 04/05 DDL 到位后的库结构校验用例 | 待办 |
| 6 秒 vs 历史 60 秒差异报告模板（切换前评估） | 待办（P4 前） |
| 接口自动化脚本骨架（pytest/requests） | 待办（环境就绪后） |

---

### 附：测试执行记录模板

| 用例 ID | 执行人 | 执行时间 | 环境/版本 | 结果（PASS/FAIL/BLOCKED） | 实际结果 | 缺陷 ID | 备注 |
|---|---|---|---|---|---|---|---|
|  |  |  |  |  |  |  |  |
