# 外呼三期 F1 缺陷修复回归报告

> 版本：v1.0（定向回归）｜执行人：测试工程师（团队代理）｜执行日期：2026-12-16
> 被测代码：`dev/postcall-billing` HEAD `0139f03`。取码方式：在上一轮验证副本（`main b3b4407` + 三期累计补丁 = `a9eb75d`）上应用 `feature-postcall-billing-fix/postcall-billing-fix.patch`，`git apply --check` 干净通过。
> 上一轮报告：[phase3-execution-report.md](./phase3-execution-report.md)（F1）
> 约束：**未修改业务代码**；集成工程 `/tmp/waihu-it5`，工作区仅新增本报告。

---

## 1. 结论

| 项 | 结果 |
|---|---|
| 后端单测 `mvn test` | **110/110 全绿**（较上轮 108 增加 2 条，与开发声明一致） |
| 后端 `mvn -DskipTests package` | **成功**，`jiuhuo-wh-platform.jar` 64,148,471 bytes |
| 集成回归（5 个测试类） | **35/35 全绿**（上轮 34 条 + 新增 1 条定向用例；上轮唯一失败项转绿） |
| **F1 关闭判定** | **关闭**：两条定向断言均通过 |
| 遗留问题 | F1 无残留；原 O1–O7 未验证项不变（不阻塞） |

---

## 2. 修复内容核对（仅 2 个文件）

补丁只改 `WhPostcallServiceImpl.java` 与对应单测，未动实体注解、未动表结构：

- 新增统一写库方法 `saveTaskState(task, withStartTime)`（`WhPostcallServiceImpl.java:307-331`）：用 `LambdaUpdateWrapper` 显式 `.set(...)` 写 `status/retry_count/error_code/error_msg/next_retry_time/finish_time/duration_ms`，`withStartTime=true` 时额外写 `start_time`，因此 `null` 能真正落库。
- `executeTask` 成功/跳过分支（`:264`）、`handleFailure` 全部分支（`:299`）、`skip`（`:992`）改走该方法。
- `retry` 改走 `saveTaskState(task, true)`（`:929`），一次性清空 `next_retry_time/error_code/error_msg/start_time/finish_time` 并把 `trigger_source` 置 `MANUAL`。
- 平台按任务 id 批量重试（`:1059`）一并走该方法。

---

## 3. 定向回归证据

### 3.1 手动重试（要求 1）

用例：`PostcallIT.manualRetryClearsAllFieldsAndRunsImmediately`

| 断言 | 实际 | 结果 |
|---|---|---|
| 前置：FAILED、`retry_count=3`、`next_retry_time=+6h`、`error_code=ASR_FAILED`、`error_msg=旧错误`、`start_time/finish_time` 有值 | 构造成功（`getNextRetryTime()!=null`、`getStartTime()!=null`） | PASS |
| 调用 `retry(recordId,"ASR")` 返回状态 | `PENDING` | PASS |
| 库内 `next_retry_time` | **null** | PASS |
| 库内 `error_code` / `error_msg` | **null / null** | PASS |
| 库内 `start_time` / `finish_time` | **null / null** | PASS |
| 库内 `retry_count` | **0** | PASS |
| `trigger_source` | `MANUAL` | PASS |
| **立即待执行** | `dispatchPending(10)` 返回 **1**（无需等旧 6h 退避，第一次扫描即被抢占执行） | PASS |

### 3.2 不可重试的 ERP 拒绝（要求 2）

用例：`PostcallIT.f1_nullFieldsNotCleared`（上一轮的失败用例，现已转绿）

| 断言 | 实际 | 结果 |
|---|---|---|
| 真实 HTTP 500 → 任务 `FAILED`、`next_retry_time` 有值（可重试） | 符合 | PASS |
| ERP 改 400 后执行 → `error_code=ERP_REJECTED` | 符合 | PASS |
| 终态 `next_retry_time` | **null** | PASS |
| 直接调用 `compensate()`（无人工改库） | 任务仍为 **FAILED**，未被重新放回 PENDING | PASS |

> 说明：上一轮该用例最后一段曾由测试代码人为把 `next_retry_time` 改到过去以模拟「时间到点」；修复后该列已为空，故改为直接调用 `compensate()` 验证，语义更贴近真实补偿扫描（`status='FAILED' AND next_retry_time IS NOT NULL AND <= NOW()`），断言更严格。

### 3.3 其余三期用例未回退

| 类 | 条数 | 结果 |
|---|---|---|
| `PostcallIT`（状态机/退避/DEAD/30min 回收/抢占/ERP 关闭+白名单+409/4xx/手动重试/跳过/批量统计） | 15 | 全绿 |
| `BillingIT`（充值确认幂等/流水余额/欠费冲销/试算/重算/作废/余额支付/勾稽/开票流转/DTO 脱敏/对账） | 12 | 全绿 |
| `MigrationIT`（19/20 可重复执行，H2 等价） | 2 | 全绿 |
| `RegressionP0IT`（CDR 回调幂等+入队、61s=0.132、step=60→0.30、0 秒 0 元） | 3 | 全绿 |
| `SchemaSmokeIT`（50 张表与实体映射） | 3 | 全绿 |

---

## 4. 遗留问题

| # | 项 | 说明 |
|---|---|---|
| R1 | 未在真实 MySQL/预发环境验证 | 19/20 号脚本仍只在 H2 等价环境验证；上线前按「空库 → 重复执行 → 改配置再执行」三步验证 |
| R2 | Controller/权限码层未做接口级验证 | 本轮与上轮均为服务层集成；`menu./btn.` 权限码、租户隔离、错误码映射需联调冒烟 |
| R3 | 真实 ASR/AI/ERP/Redis、前端 UI、性能（D14）、并发（D15）未验证 | 沿用上轮结论，不阻塞本期 |
| R4 | 出账勾稽守卫日常路径为恒等式 | 保留作为并发兜底，已用反射验证逻辑与差异输出 |
| R5 | `retry` 后 `duration_ms` 未清空 | 新方法会写入 `duration_ms`，但 `retry` 未显式置空，重试后该列保留上一次耗时；仅运维展示口径，不影响调度与金额，建议后续一并清空 |

> R5 为代码走查发现（未作为失败用例断言）的小口径问题（P4，不阻塞）：`retry()` 未调用 `task.setDurationMs(null)`，因此 `saveTaskState` 会写入旧值。若产品要求「重试后耗时归零」，开发可在 `retry` 中补一行 `task.setDurationMs(null)`。

---

## 5. 准入结论

- **F1 已修复并关闭**：手动重试五字段清空 + 立即调度、不可重试 ERP 拒绝不再被补偿入队，两项定向断言与全量 35 条集成用例均通过。
- 110 条单测、打包、上轮全部三期验证项均未回退。
- **建议准入**；上线前补齐 R1–R3 的环境类验证（真实 MySQL 执行 19/20、接口权限码冒烟、真实外部依赖与 UI/性能）。R5 可不阻塞发布，随下个迭代处理。

---

## 6. 附：测试资产

- 待测代码：`/tmp/waihu-ts`（`a9eb75d` + F1 修复补丁 = `0139f03`）
- 集成工程：`/tmp/waihu-it5`（已同步修复后的 `WhPostcallServiceImpl` 与单测）
- 新增用例：`PostcallIT.manualRetryClearsAllFieldsAndRunsImmediately`
- 单测复核：`mvn test` → `Tests run: 110, Failures: 0, Errors: 0`
