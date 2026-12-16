# 外呼三期「通话后处理 + 账单发票」验证报告

> 版本：v1.0（首轮验证）｜执行人：测试工程师（团队代理）｜执行日期：2026-12-16
> 被测代码：`dev/postcall-billing` HEAD `a9eb75d`。取码方式：在 `main`（`b3b4407`）快照上依次应用 `feature-line-fix/line-capability.patch` → `feature-task-seat/task-seat.patch` → `feature-task-seat-fix/task-seat-fix-only.patch`（等价 `994654b`）→ `feature-postcall-billing/postcall-billing.patch`，四个补丁 `git apply --check` 全部干净通过。
> 依据：[06-post-call-automation-contract.md](file:///trae/shared/agv2_9f661563cde1fa2e565471c5f9e705383eabf2e4/design/06-post-call-automation-contract.md)、[07-billing-invoice-gap-contract.md](file:///trae/shared/agv2_9f661563cde1fa2e565471c5f9e705383eabf2e4/design/07-billing-invoice-gap-contract.md)、[phase1-test-plan.md](./phase1-test-plan.md)
> 约束：**未修改任何业务代码**；测试工程在 `/tmp/waihu-it5`，临时脚本在工作区外；工作区仅新增本报告。

---

## 1. 结论速览

| 项 | 结果 |
|---|---|
| 后端单测 `mvn test` | **108/108 全绿**（与开发声明一致，新增 29 条：后处理状态机/退避/幂等/回收/勾稽/充值/开票） |
| 后端 `mvn -DskipTests package` | **成功**，`target/jiuhuo-wh-platform.jar` 64,147,686 bytes |
| 前端 `npm ci && npm run build` | **成功**（80 个包，`dist/` 正常产出） |
| 集成用例（H2 MySQL 模式 + 真实 Mapper/Service/事务） | **34 条：33 通过 / 1 失败** |
| 迁移脚本 19 / 20 可重复执行（H2 等价模拟） | **通过**（两次执行结构不变，配置不覆盖，期初流水不重复） |
| P0 回归（CDR 回调幂等、6 秒计费 61s=0.132、`line.billing.step=60`） | **通过** |
| 缺陷 | **1 个（P2，F1）**，影响「手动重试立即执行」与「不可重试错误直接终态」两条契约 |
| 准入结论 | **整改后准入**：F1 修复并回归通过即可放行；其余为环境类未验证项 |

---

## 2. 环境与执行方式

| 项 | 值 |
|---|---|
| JDK | Temurin 17.0.21.1+2（`/tmp/dl/jdk-17.0.21.1+2`） |
| Maven | 3.9.16，本地仓库 `/tmp/m2repo`，镜像 aliyun，代理 `127.0.0.1:18080` |
| 数据库 | 环境无 MySQL/MariaDB/Docker，**全部后端集成用例使用 H2 2.2.224 MySQL 兼容模式**：`jdbc:h2:mem:whit;MODE=MySQL;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DATABASE_TO_UPPER=FALSE` |
| H2 结构来源 | 由 `db/02、05、08、09、10、11、12、15、16、18、19、20` 自动转换为 50 张表（脚本 `/tmp/waihu-test/gen_schema.py`），仅做类型/索引语法等价改写（`json/text→CLOB`、`GENERATED ... STORED→AS`、去 `AFTER`、索引名加表前缀），**未改业务列语义** |
| 方言垫片 | 仅 `DATE_SUB(NOW(), INTERVAL ? SECOND) → DATEADD('SECOND', -?, NOW())`、`CAST(x AS UNSIGNED) → CAST(x AS BIGINT)`（测试侧 MyBatis 拦截器，业务代码零改动） |
| 外部依赖 | ASR 用 `@MockBean` 替身（只覆盖 `available/transcribe/model`）；ERP 写回用**本地 HttpServer 桩**（真实走 `WhErpWritebackClient`，因此 200/409/4xx/5xx 分支是被真实覆盖的）；Redis 未启动（不使用回调 nonce 场景） |

执行命令：

```bash
export JAVA_HOME=/tmp/dl/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:/tmp/dl/apache-maven-3.9.16/bin:$PATH
MAVEN_ARGS= mvn -B -s /tmp/waihu-test/settings.xml -gs /tmp/waihu-test/settings.xml test          # 108
MAVEN_ARGS= mvn -B -s /tmp/waihu-test/settings.xml -gs /tmp/waihu-test/settings.xml -DskipTests package
MAVEN_ARGS= mvn -B -s /tmp/waihu-test/settings.xml -gs /tmp/waihu-test/settings.xml -Dtest='*IT' test   # 34
```

---

## 3. 统计

| 类别 | 用例数 | 通过 | 失败 | 阻塞 |
|---|---|---|---|---|
| 后端单测（18 个测试类） | 108 | 108 | 0 | 0 |
| 集成（SchemaSmoke 3 / Postcall 14 / Billing 12 / Migration 2 / RegressionP0 3） | 34 | 33 | 1 | 0 |
| **合计** | **142** | **141** | **1** | **0** |

失败用例唯一：`PostcallIT.f1_nullFieldsNotCleared`，归属缺陷 **F1**（见 §5）。

---

## 4. 逐项验证证据

### 4.1 后处理流水线（契约 06，C1–C12）

| 验收点 | 用例 | 实际 | 结果 |
|---|---|---|---|
| 状态机 CDR→ASR→SUMMARY→ERP | `pipelineRunsAsrThenSummary` | ASR `SUCCESS` → 自动建 SUMMARY → `SUCCESS`；`wh_transcript(DONE, v1, AUTO_PIPELINE)`；小结与 `summary_code` 落库；`postcall_status=SUCCESS`；两段各一条 `wh_postcall_attempt` | PASS |
| C2 重复回调只 1 条任务 | `enqueueIsIdempotent` | 连续 3 次入队仅 1 条 ASR 任务，`idem_key=recordId:ASR` | PASS |
| C3 未接通/时长不足不入队 | `skipsUnconnectedAndShortCalls` | `NO_ANSWER` 与 3 秒通话均 0 任务，`postcall_status=NONE` | PASS |
| C4 退避 1m/5m/15m/1h/6h + DEAD | `backoffSequenceAndDead` | 5 次失败分别落在 +60s/+300s/+900s/+3600s/+21600s（±30s 容差），第 6 次 `DEAD`、不再排期、6 条 attempt | PASS |
| C12 幂等与抢占 | `claimPreventsDoubleExecution` | 第二次 `executeTask` 返回 false，`claim()` 受影响行数 0，attempt 仅 1 条 | PASS |
| C6 RUNNING 30 分钟回收 | `reclaimsStaleRunningTask` | `start_time=-31min` → 补偿后 `PENDING`、`retry_count+1`、`error_code=TIMEOUT`，写 TIMEOUT 明细 | PASS |
| C7 ERP 默认关闭 | `erpDisabledByDefault` | 不创建 ERP 阶段，`postcall_status=SUCCESS`，ERP 桩 0 次调用 | PASS |
| C8 白名单 + 重复写回拦截 | `erpWritebackWhitelistAndDedup` | 请求体仅含 `followType/followTime/followResult/followRemark/nextFollowTime`；不含 fee/amount/lineCode/score/cost；重复执行 `SKIPPED(NO_CHANGE)`，ERP 仅被调用 1 次，审计 1 条 | PASS |
| C9 ERP 409 视为成功 | `erp409TreatedAsSuccess` | 真实 HTTP 409 → 阶段 `SUCCESS`，`response_msg` 含 409 | PASS |
| ERP 5xx 可重试 / 4xx 不可重试 | `erpServerErrorIsRetryable` | 5xx → `FAILED/ERP_FAILED` 且排下次重试，聚合 `PARTIAL`；4xx → `FAILED/ERP_REJECTED` | PASS（残留问题见 F1） |
| 手动重试/跳过与错误码 | `manualRetryResetsTask`、`manualSkipWithReason` | 4901/4902/4904 正确；重试后 `PENDING`、`retry_count=0`、`trigger=MANUAL`；跳过写 `MANUAL_SKIP` + `wh_operation_audit(biz_type=POSTCALL_SKIP)` | PASS（重试立即执行项见 F1） |
| P2/P4 批量状态与统计 | `batchStatusAndStatistics` | 一次查询返回多通话状态；统计含 asr/topErrors | PASS |

### 4.2 账单与发票（契约 07，D1–D12）

| 验收点 | 用例 | 实际 | 结果 |
|---|---|---|---|
| D1 重复确认到账 | `rechargeConfirmIsIdempotent` | 第二次确认不重复上账、流水仍 2 条、返回同一结果 | PASS |
| D2 充值 10000 + 赠送 500 | 同上 | 余额 10000→10500；流水 `RECHARGE`+`GIFT` 两条；`total_recharge=10500`；同 `order_no` 重复登记被拒 | PASS |
| D3 欠费停用恢复 + 逐笔冲销 | `rechargeRestoresArrearsStatus` | 状态 2→1；余额 250 全部冲销欠费，`paid_amount=250`、`arrears_amount=50`、写 `ARREARS_PAY` 流水 | PASS |
| D6 余额=流水、五数勾稽 | `rechargeConfirmIsIdempotent`、`dryRunThenGenerate` | `Σ(amount×direction)=balance`；`期初+充值−消费=期末`（10.00 消费）；`due_date=账期末+15 天` | PASS |
| B4 试算不落库 / 正式出账 | `dryRunThenGenerate` | dryRun 返回 usageCount/usageAmount 且 0 条账单；正式出账补齐 `bill_no`、账期起止、期初期末 | PASS |
| D5 勾稽不平拒绝出账 | `reconcileGuardRejectsUnbalancedInvoice` | 守卫抛「账单勾稽不平，拒绝出账…差异通话 WH-IT-CALL-8」 | PASS（可达性见 O1） |
| B5/B6 重算/作废 | `recalculateAndVoid` | 重算后总额 8→10；作废 `VOID`；作废后重算被拒；重复作废幂等 | PASS |
| D4 余额支付 | `payBillByBalance`、`payBillDeductsBalanceWhenEnabled` | 默认 `deducted=false` 不扣余额；开关开后扣 10 元、写 `CONSUME`、`total_consumed=10`；余额不足拒绝；重复支付幂等；已付不可作废 | PASS |
| R5 退款只退本金 | `refundOnlyPrincipal` | 550 → 退 500 → 余额 50（赠送不退），写 `REFUND` 反向流水，状态 `REFUND` | PASS |
| R4 撤销未到账 | `cancelUnpaidRecharge` | 状态 `FAILED`，余额不变，再确认被拒 | PASS |
| D7–D10 开票流转 | `invoiceApplyFlow` | 可开票额 300；超限返回 `4A01` 并带上限；专票缺开户行拒绝；申请占用在途额度（300→200）；审核 `APPROVED`；登记 `ISSUED` 后账单 `invoice_amount=100`；账单支付状态不变；重复登记幂等 | PASS |
| D11 企业端不含成本 | `tenantDtoHidesCostFields` | 企业端详情/列表 JSON 无 `totalLineCost/grossProfit/lateUsageCount`，DTO 类无对应 getter；平台端返回成本与毛利 | PASS |
| C1–C3 对账 | `reconcileRuns` | 对账产出 `reconcile_no`，落 `wh_reconcile_result`，详情可查 | PASS |

### 4.3 迁移脚本 19 / 20（可重复执行）

| 断言 | 实际 | 结果 |
|---|---|---|
| 19 首次执行 | 建 3 张表；`wh_call_record` 增 `recording_local/postcall_status/postcall_update_time`；`wh_transcript` 增 `source/transcript_version`；写 11 项配置 | PASS |
| 19 第二次执行 | 结构/配置数量不变；运营已改的 `postcall.autoTranscribe=false` 不被覆盖 | PASS |
| 20 首次执行 | 建 4 张表；账户增 4 列；账单增 11 列；写 `billing.invoice.*` 配置；存量余额生成 1 条 `ADJUST/INIT` 期初流水 | PASS |
| 20 第二次执行 | 结构不变；期初流水仍 1 条 | PASS |

> 说明：MySQL 的 `SET @c := …; SET @s := IF(@c=0,'ALTER …','DO 0'); PREPARE/EXECUTE` 在 H2 不可执行，测试侧用「查 `information_schema` → 决定是否执行 ALTER」等价实现，`CREATE TABLE IF NOT EXISTS` 与 `INSERT … WHERE NOT EXISTS` 原样执行两次。**真实 MySQL 8.0 未执行**（见 §6）。

### 4.4 回归

| 项 | 证据 | 结果 |
|---|---|---|
| CDR 回调幂等 + 后处理入队 | `cdrCallbackIdempotentAndEnqueuesPostcall`：首回调状态归一 `CONNECTED`、时长 61、费用>0、1 条用量、1 条 ASR 任务；重复回调无新增用量/任务、费用不变 | PASS |
| 6 秒切片计费 | `sixSecondSlicingAndZeroSecond`：单价格 0.12 时 61 秒 = **0.132**（4 位小数不丢分）；0 秒接通金额 0、不产生欠费 | PASS |
| `line.billing.step=60` 口径 | `billingStep60FallsBackToMinute`：61 秒按 2 分钟 = **0.30** | PASS |
| 任务/坐席/线路未被破坏 | 三期补丁未改动 `WhCallTaskServiceImpl`、`WhSeatServiceImpl`、`WhLineRoutingService`、`WhBillingService(charge/settle)`；本轮 108 单测含 TK 11 条、ST 8 条、选路 5 条、计费 12 条全部通过，与二期 27 条集成结论一致 | PASS |
| 启动冒烟 | 每轮集成上下文（H2）均正常启动，无 MyBatis 解析错误 | PASS |

---

## 5. 问题清单

### F1（P2，阻塞准入）终态/重置用 `updateById` 置空字段不落库，导致手动重试不立即生效、不可重试错误被补偿重试

| 项 | 内容 |
|---|---|
| 现象 | ① 对 `DEAD`/`FAILED` 任务手动重试（`retry`）后，`status` 变 `PENDING`、`retry_count=0`，但 `next_retry_time`、`error_code`、`error_msg` 仍是旧值；② 任务仍受旧退避时间阻塞，调度器（`selectDispatchable` 要求 `next_retry_time IS NULL OR <= NOW()`）**不会立即执行**，最坏要等 6 小时；③ 不可重试错误（如 ERP 4xx → `ERP_REJECTED`）在 `handleFailure` 里把 `next_retry_time` 置空，但同样未落库，5 分钟补偿任务会把它重新放回 `PENDING`，把「不可重试」变成最多再重试 `maxRetry` 次，重复调用 ERP。 |
| 复现步骤（H2 集成） | 1) 通话 61s 有录音，`postcall.erpWriteback.enabled=true`，ERP 桩先返回 500 → ERP 阶段 `FAILED` 且 `next_retry_time≈+1min`；2) ERP 桩改 400，把任务置 `PENDING` 后 `executeTask` → `ERP_REJECTED`，读取 `next_retry_time` 仍为旧值；3) 把 `next_retry_time` 改到 1 分钟前 → `compensate()` 后任务回到 `PENDING`（应保持终态）；4) 另一路：ASR 失败 1 次后把任务置 `DEAD(retry=5, next_retry_time=+6h)`，`retry(recordId,"ASR")` 后 `next_retry_time` 仍为 +6h，`dispatchPending` 返回 0。 |
| 影响 | 契约 06 §3.4「手动重试优先级最高、立即执行」不成立（最长延迟 6h）；§3.3「不可重试错误直接终态、不浪费重试次数」不成立（补偿会再重试至多 5 次，产生无效 ERP 调用与审计噪音）；运维页会显示成功/待执行任务上的旧错误码。不影响金额与数据一致性。 |
| 根因 | MyBatis-Plus 默认更新策略 `NOT_NULL`，`updateById` 不把 `null` 字段写入 UPDATE 语句；以下位置用 `setXxx(null)` 期望清空但实际未清空。 |
| 代码位置 | `service/impl/WhPostcallServiceImpl.java`：`retry` L888-L898（`setNextRetryTime(null)/setErrorCode(null)/setErrorMsg(null)` + L898 `updateById`）；`skip` L954-L961；`handleFailure` L286-L299（终态与 DEAD 分支的 `setNextRetryTime(null)`）；`executeTask` 成功分支 L260。 |
| 失败用例 | `PostcallIT.f1_nullFieldsNotCleared`（另外 `manualRetryResetsTask` 已按契约「重试后立即执行」改为先清空旧时间再跑流水线，未计入失败） |
| 建议修复 | 这三处改用 `UpdateWrapper` 显式 `.set("next_retry_time", null)`，或对 `next_retry_time/error_code/error_msg` 标注 `@TableField(updateStrategy = FieldStrategy.ALWAYS)`（`start_time/finish_time` 同理）。修复后回归：`retry` 后立即 `dispatchPending` 应执行、4xx 终态在补偿后仍为 `FAILED`。 |

---

## 6. 未验证 / 阻塞项（不改变本轮结论，但上线前必须补）

| # | 未验证项 | 原因 | 建议 |
|---|---|---|---|
| O1 | 出账勾稽守卫在日常路径上是恒等式（账单金额与用量同源计算），D5 只可能在「两次查询之间并发插入用量」时触发 | 已用反射直接验证守卫逻辑与差异输出；接口层无法构造 | 保留守卫作为并发兜底；如需可测，考虑把用量快照传入并允许外部指定 |
| O2 | 19/20 号脚本未在真实 MySQL 8.0 执行 | 环境无 MySQL/MariaDB/Docker | 预发库按「空库 → 重复执行 → 改配置再执行」三步验证；重点看 `PREPARE/EXECUTE`、生成列唯一键、`ALTER` 锁窗口 |
| O3 | Controller 层（P1–P9、R1–R6、A1–A3、B1–B7、I1–I6、C1–C3 的 URL/权限码/入参校验/错误码映射） | 本轮为服务层集成，未起 HTTP 层与权限拦截器 | 联调环境做接口级冒烟，重点验 `menu./btn.` 权限码与租户隔离 |
| O4 | 真实 ASR / AI 小结 / ERP 接口、真实 Redis（回调 nonce 防重放）、真实线路计费 | 外部依赖不可用 | 联调补齐；本轮 ERP 已用本地 HTTP 桩覆盖 200/409/4xx/5xx 分支 |
| O5 | 前端 UI（后处理列/时间线/运维队列/充值/账单/开票页面）与性能（D14）、并发（D15） | 仅完成 `npm run build` | UI 走查 + 1,000 租户出账与账单详情 P95 压测 |
| O6 | C5（ASR 成功 + AI 失败 → SUMMARY 独立重试、`PARTIAL`） | 无 AI 配置时走兜底小结，无法在集成层构造 AI 失败 | 由 `WhPostcallServiceImplTest` 单测覆盖；联调再用真实 AI 故障演练 |
| O7 | 0 秒通话仍写入一条金额 0 的用量行 | 行为与「不写月话费/账户」一致，仅与「不写用量」字面表述有差异 | 与产品确认口径，无需改代码 |

---

## 7. 准入结论

- **构建链路健康**：108 单测全绿、打包成功（64.1 MB）、前端构建成功。
- **三期主链路可用**：后处理状态机、退避与 DEAD、30 分钟回收、幂等与抢占、ERP 默认关闭/白名单/409、充值确认幂等与流水一致性、勾稽守卫、试算/重算/作废、开票流转、企业端 DTO 脱敏，均在真实 Mapper/Service/事务下验证通过；迁移 19/20 语义可重复执行。
- **P0 未回退**：CDR 回调幂等、6 秒计费（61s=0.132）、`step=60` 口径、任务/坐席/线路核心逻辑（未改动 + 单测全绿）。
- **唯一缺陷 F1（P2）** 命中两条契约（手动重试立即执行、不可重试终态），修复成本低（3 处显式 set null），**建议修复后由本任务做一次定向回归再放行**；若业务允许「手动重试受旧退避时间约束」的临时口径，也可带缺陷上线并在下个迭代修复，但需产品书面确认。
- 上线前必须补齐：预发 MySQL 执行 19/20、接口层权限码冒烟、真实 ASR/ERP/Redis 联调、前端 UI 走查与出账性能验证。

---

## 8. 附：测试资产

- 待测代码工作副本：`/tmp/waihu-ts`（base `b3b4407` + 三期累计补丁 = `a9eb75d`）
- 集成工程：`/tmp/waihu-it5`（主工程 + H2 依赖 + `src/test/java/com/huake/erp/wh/it`）
  - `BaseIT`（清库、登录态、通话/账户/用量/欠费夹具）、`ItConfig` + `H2DialectInterceptor`（仅方言改写）
  - `SchemaSmokeIT`(3)、`PostcallIT`(14)、`BillingIT`(12)、`MigrationIT`(2)、`RegressionP0IT`(3)
  - `src/test/resources/h2/schema.sql`（50 张表，由 db 脚本自动生成）、`application-h2it.yml`
- 辅助脚本：`/tmp/waihu-test/gen_schema.py`（DDL 转换）
- 历史报告：[phase1-execution-report.md](./phase1-execution-report.md)、[phase2-execution-report.md](./phase2-execution-report.md)、[phase2-fix-regression-report.md](./phase2-fix-regression-report.md)
