# 外呼线路一期 缺陷修复回归报告

> 版本：v1.0（回归验证）
> 执行人：测试工程师（团队代理）｜执行日期：2026-12-16
> 被测代码：`dev/line-capability` 修复版（用户告知 HEAD `126fd4e`），通过 `feature-line-fix/line-capability.patch`（累计补丁）在 `dab9dff` 基线上应用
> 对上一轮执行报告：[phase1-execution-report.md](./phase1-execution-report.md)（5 条缺陷 D1–D5）
> 约束：**未修改业务代码**；测试工程在 `/tmp/waihu-fix`、`/tmp/waihu-it2`，临时脚本在 `/tmp/waihu-test`

---

## 1. 回归结论

| 项 | 结果 |
|---|---|
| 后端单测 `mvn test` | **48/48 全绿**（较上轮 42 增加 6 条，正好对应 5 个缺陷） |
| 后端 `mvn package` | **成功**（`jiuhuo-wh-platform.jar`，63.9 MB） |
| 前端 `npm ci` + `npm run build` | **成功**（dist 正常产出） |
| 服务层回归（H2 + 本地 TCP/HTTP） | **50/50 全绿**：上轮 38 条基线用例 + **12 条回归专项** |
| 缺陷回归 | **5/5 关闭**（D1、D2、D3、D4、D5 均按验收口径验证通过） |
| 迁移脚本 16/17 | H2 等价模拟通过；**真实 MySQL 未执行**（不可达），已列为遗留验证项 |
| 准入结论 | **可以进入下一阶段（P2）**；建议在真实 MySQL 执行 16/17 号脚本后再做一次 30 分钟冒烟确认 |

---

## 2. 取码与执行方式（含踩坑说明）

```bash
# bundle 为 shallow 边界生成（9a81188）产物，直接在旧分支上 clone 会缺父提交；
# 本次按建议改用累计 patch，在 main 基线上应用：
git clone -q /workspace/waihu-dz06bn31 /tmp/waihu-fix
cd /tmp/waihu-fix && git checkout -B dev/line-capability-fix dab9dff
git apply /trae/shared/.../feature-line-fix/line-capability.patch   # 校验与落盘均成功

mvn -B test            # 48/48
mvn -B -DskipTests package
cd ../jiuhuo-wh-platform-web && npm ci && npm run build

# 回归专项：H2(MySQL 模式)+本地 ServerSocket/HttpServer，工程在 /tmp/waihu-it2
mvn -B test -Dtest='*IT'
```

> 说明：直接在 `9a81188` 上 `git apply` 会报「文件已存在」，因为该 patch 是**从 main 起的累计补丁**；在 `dab9dff` 上应用后与修复版内容一致。

---

## 3. 逐项回归结果

### 3.1 BL-05 / D1 金额精度与按通累计 —— 通过

| 断言 | 实际 | 结果 |
|---|---|---|
| 61 秒 11 片 × 0.012 = 0.132 | `wh_billing_usage.amount = 0.1320`（`decimal(12,4)`） | PASS |
| 线路成本同切片 | `line_cost = 0.088`（11×0.008） | PASS |
| 月话费同步 | `wh_phone_auth.month_fee = 0.132` | PASS |
| 3 通 61 秒累计不丢分 | 三条 usage 合计 **0.396**（非 0.39），`month_fee = 0.396` | PASS |
| 幂等重放 | 同一 `call_record_id` 仅 1 条 usage，金额不变 | PASS |

证据：`RegressionBillingIT.amountKeepsFourDecimals / accumulateWithoutRoundingLoss`、`BillingIT.sixSecondSlicingTable / idempotentUsage`。
代码：`WhBillingService.settle` 改为 `setScale(4)` 后 `stripTrailingZeros`（不足 2 位补 2 位），`db/16_billing_amount_precision.sql` 放宽 usage/月话费/账单/账户/欠费/最低消费精度。

### 3.2 BL-12 / D2 `line.billing.step=60` 回退 —— 通过（附口径说明）

| 断言 | 实际 | 结果 |
|---|---|---|
| 61 秒按分钟口径 | `billable_sec = 120`、`billable_minutes = 2`、`amount = 0.24`（单价 0.12/分钟） | PASS |
| 成本切片等价 | `billable_slices = 20`（=2 分钟 × 10 片），成本口径与收入同源 | PASS |
| 历史不重算 | 切换前落账的 0.132 话单金额不变 | PASS |
| 告警 | 日志出现 `线路计费按配置 line.billing.step=60 回退到旧口径：不足一分钟按一分钟（仅影响新话单）` | PASS |

> **口径澄清（非缺陷）**：需求描述中的「61s→0.30」是以 **0.15 元/分钟** 为例；回归用租户规则单价 **0.12 元/分钟**，故为 `2×0.12 = 0.24`。分钟口径本身正确，金额随单价线性变化，请产品/财务按实际单价核对预期值。

### 3.3 LN-D04 / D3 HTTP 拨测业务码 —— 通过

| 断言 | 实际 | 结果 |
|---|---|---|
| HTTP 200 + `{"code":40001}` | `result=FAIL`，带业务错误码，`consecutive_fail=1` | PASS |
| 连续 3 次业务失败 | 健康置 `DEGRADED`，写 `STATE_CHANGE → DEGRADED` 事件 | PASS |
| HTTP 200 + 业务成功 | `SUCCESS` | PASS |
| HTTP 404 | `FAIL`（不再把 4xx 当成功；仅 2xx 才解析业务码） | PASS |

### 3.4 LN-D05 / D4 试呼开关与健康隔离 —— 通过

| 断言 | 实际 | 结果 |
|---|---|---|
| 开关关闭 | 返回 `TEST_CALL_DISABLED`，`disabled=true`、`healthAffected=false`；**不落 `wh_line_probe`**、**不创建/修改健康快照** | PASS |
| 开关开启 + 试呼失败 | 单独落 1 条 `probeType=TEST_CALL` 的 FAIL 记录；健康仍 `HEALTHY`、`consecutive_fail=0`、`fail_rate=0` | PASS |
| 失败率窗口 | `recentProbes` 排除 `TEST_CALL`，试呼不再污染 10 次窗口 | PASS |

### 3.5 0 秒接通（D5 / BL-01 边界）—— 通过

| 断言 | 实际 | 结果 |
|---|---|---|
| 计费秒数/切片 | `billable_sec=0`、`billable_slices=0`（不再补足最低 30 秒） | PASS |
| 金额 | `amount=0.0000` | PASS |
| 月话费/月次数 | `month_fee` 不变、`month_call_count` 不 +1 | PASS |
| 账户 | 金额 ≤0 不触发资金结算（`settleFunds` 早退） | PASS |

### 3.6 唯一键 16/17 号脚本（H2 等价模拟 + 重复执行）—— 通过

| 断言 | 实际 | 结果 |
|---|---|---|
| 16：2 位精度下 0.132→0.13（修复前） | 复现成立，说明脚本必要性 | PASS |
| 16：放宽到 `decimal(12,4)` 后可存 0.132，3 条求和 0.396 | 成立；H2 上重复执行 `ALTER COLUMN` 两次不报错 | PASS |
| 17：活跃行 `line_code` 重复插入被库拒绝 | 唯一键冲突 | PASS |
| 17：逻辑删除后同编码可重建、再次删除不冲突 | 生成列 `active_line_code` 在 `delete_flag=1` 时为 NULL，多条 NULL 共存 | PASS |
| 17：号码 `phone_no` 同上 | 成立 | PASS |
| 17：脚本重复执行幂等 | H2 用 `ADD COLUMN IF NOT EXISTS` / `CREATE UNIQUE INDEX IF NOT EXISTS` 模拟两次均无异常 | PASS |

> 说明：MySQL 脚本用 `information_schema + PREPARE` 实现幂等、用 `GENERATED ALWAYS AS ... STORED` 实现生成列；H2 **语法不同**，本项是「语义等价模拟」，不等于在 MySQL 8.0 上执行成功。

### 3.7 构建与既有能力回归 —— 通过

- 单测 48/48：新增 6 条恰为 `WhBillingServiceTest`（0.132 精度、60 秒回退、0 秒不计费）+ `WhLineHealthServiceTest`（HTTP 业务码降级、试呼关闭不动健康、试呼失败单独记录）。
- 上轮 38 条基线用例全部复跑通过：线路档案/号码/费率 CRUD（10）、TCP 拨测与五态状态机（4）、主备切换与回切（7）、选路与离线禁呼（9）、计费切片与快照（7）、上下文冒烟（1）。
- 前端 `npm ci` + `vite build` 成功（产物 `dist/`），未做浏览器 UI 验证（无后端服务与登录态）。

---

## 4. 遗留问题与风险（不阻塞本期准入）

| # | 问题 | 影响 | 建议 |
|---|---|---|---|
| R1 | 16/17 号脚本**未在真实 MySQL 8.0 执行**（本环境 MySQL 不可达） | `GENERATED ALWAYS ... STORED`、`ALTER ... MODIFY` 在大表上的锁时长、以及「已有重复活跃数据导致唯一键创建失败」均未实测 | 上线前在预发库执行 16→17，先跑重复数据检查（`SELECT line_code,COUNT(*) FROM wh_line WHERE delete_flag=0 GROUP BY line_code HAVING COUNT(*)>1`），并评估 `ALTER` 锁窗口 |
| R2 | 17 号脚本只覆盖 `wh_line.line_code` 与 `wh_line_number.phone_no` | `wh_line_group.group_code` 仍是服务层校验，并发可重复 | 下一轮补齐组编码唯一键 |
| R3 | 60 秒口径下成本按 20 个 6 秒切片折算（等价 2 分钟） | 与「成本/收入单一口径」自洽，但 `billable_slices` 语义变为「折算片数」，对账报表若按 `billable_sec/6` 重算会差 2 倍 | 对账/报表统一以 `amount` 与 `line_cost` 为准，或在 60 口径时把 `billable_slices` 置为 `billable_sec/60*10` 的显式字段 |
| R4 | 试呼拨测真实外呼仍未联调 | 当前用本地桩验证「记录隔离」；真实线路商试呼会产生费用，且 `testPhone`/主叫配置依赖账号协议参数 | 提供线路商测试号后在 P2 补测 |
| R5 | 16 号脚本为单向放宽 | 回滚需另写缩容脚本（可能因超精度值失败） | 保留回滚预案，落库前备份 `wh_billing_usage` |
| R6 | 真实 MySQL/Redis/线路商/UI 仍未验证（沿用上轮结论） | 多租户隔离、回调 nonce 防重放、平台端鉴权、账单对账等未覆盖 | 进 P2 前提供可用环境 |

---

## 5. 结论

- **5 个缺陷全部修复并回归通过**，且每个缺陷都有对应的自动化用例固化（单元 6 条 + 服务层回归 12 条），后续可防回退。
- 构建链路（后端测试/打包、前端构建）均绿。
- **建议准入 P2**：条件是把 16/17 号脚本在真实 MySQL 预发库执行通过（含重复数据清理与锁窗口确认），并补一次真实环境冒烟；R2–R5 作为 P2 期间的跟踪项，不阻塞。
