# 外呼线路一期 测试执行报告

> 版本：v1.0（执行报告）
> 执行人：测试工程师（团队代理）
> 执行日期：2026-12-16
> 被测代码：`waihu` 分支 `dev/line-capability`，HEAD `9a81188`（「线路一期已合入 P0 分支」）
> 对应用例基线：`test-plan/phase1-test-plan.md` v0.2（152 条，P0=64）
> 约束遵守：**未修改任何业务代码**；临时工程与脚本全部放在工作区外（`/tmp/waihu-test-line`、`/tmp/waihu-it`、`/tmp/waihu-test`）

---

## 1. 结论先说

| 项 | 结果 |
|---|---|
| 后端单测 `mvn test` | **42/42 全绿**（9 个测试类，Failures 0 / Errors 0 / Skipped 0） |
| 后端 `mvn package` | **成功**（`target/jiuhuo-wh-platform.jar`，63.9 MB） |
| 前端 `npm ci` + `npm run build` | **成功**（node v22.23.4 / npm 10.9.9 / vite 2.9.14，产物 `dist/`） |
| 本轮用例执行 | **43 条**（P0 20 / P1 22 / P2 1）：**PASS 38，FAIL 5，ERROR 0** |
| 缺陷 | **5 条**：S2 三条（金额精度、回退开关、HTTP 拨测误判）、S3 两条（试呼开关、0 秒口径） |
| 真实环境验证 | **未覆盖**：真实 MySQL / Redis / 线路商均不可达，全部在 H2 + 本地 TCP/HTTP 模拟环境完成 |
| 准入结论 | **有条件准入下一阶段**：3 条 S2 修复并回归通过后可进入 P2（拨测/健康巡检的真实环境验收）；任务闭环与坐席授权一期代码尚未合入，仍为 BLOCKED |

一句话：**主干能力（档案/号码/费率 CRUD、TCP 拨测与状态机、主备切换与回切、选路与离线禁呼、6 秒切片与线路成本快照、回调幂等与线路快照保留）在代码级与 H2 服务层验证通过；资金精度与应急回滚两处必须先修。**

---

## 2. 执行环境与方式

### 2.1 环境实况（如实说明）

| 项 | 实况 |
|---|---|
| JDK / Maven | 沙箱初始**均无**；已下载 Temurin **17.0.21.1** 与 Maven **3.9.16** 到 `/tmp/dl`（未改系统包） |
| 出网 | 需经本地代理 `127.0.0.1:18080`；Maven 需在 `settings.xml` 的 `<proxies>` 配置代理（`-Dhttps.proxyHost` 对 Maven 3.9 解析器无效，已踩坑并解决） |
| MySQL `10.0.0.100:3306` | **不可达** |
| Redis `10.0.0.22:6379` | **不可达** |
| ERP `127.0.0.1:9999` | **不可达** |
| 数据库替代 | **H2 2.1.214（MODE=MySQL）**，自建 `h2/schema.sql`（按 `db/15_line_capability.sql` 列定义翻译，MySQL 专有语法 `information_schema+PREPARE` 无法在 H2 执行） |
| 线路模拟 | 本地 `ServerSocket`（TCP 通/断）+ `com.sun.net.httpserver.HttpServer`（可控 HTTP 响应） |
| Redis 替代 | 未启用 embedded-redis；计费/选路/切换用例不依赖 Redis，回调签名 nonce 仅在单测（Mock）中验证 |

### 2.2 执行方式

- 仓库克隆：`git clone /workspace/waihu-dz06bn31 /tmp/waihu-test-line` → `git fetch <bundle>` → `checkout -b dev/line-capability bundle/dev/line-capability`，HEAD 核对为 `9a81188`。
  - 说明：直接用 `git clone --branch dev/line-capability <bundle>` **会失败**（bundle 中 `dab9dff` 的父提交 `7c62725` 缺失，提示 `Failed to traverse parents`）。改为「先克隆含 main 历史的工作区仓库，再 fetch bundle」即可，不影响被测内容。
- 后端单测 / 打包：`mvn -B test`、`mvn -B package install -DskipTests`（Maven Central 直连镜像）。
- 服务层集成：把分支**复制**到 `/tmp/waihu-it`（迭代用工作副本），在副本内新增 `src/test/java/com/huake/erp/wh/it/*IT.java`、`src/test/resources/h2/schema.sql`、`application-h2it.yml` 与 H2 测试依赖，执行 `mvn test -Dtest='*IT'`。
  - 该副本**不属于交付代码**，`/tmp/waihu-test-line` 与 workspace 仓库均无测试改动。

---

## 3. 后端单测 42/42（明细）

| 测试类 | 用例数 | 结果 | 覆盖点 |
|---|---|---|---|
| `WhCallCdrServiceImplTest` | 9 | PASS | 回调幂等、录音不被空值覆盖、**线路快照在回调幂等更新中保留**、租户绑定、状态合并 |
| `WhBillingServiceTest` | 9 | PASS | 未接通不计费、接通后补差重算、时长变长重算、幂等保额、额度边界、并发回调累加、**6 秒切片+最低 30 秒**、**线路成本同切片** |
| `WhCallbackSignatureVerifierTest` | 6 | PASS | 缺失密钥默认拒绝、仅全局配置取密钥、DB 故障回退环境变量、nonce 业务成功后才消费、重放拒绝、Redis 故障降级 |
| `WhLineRoutingServiceTest` | 5 | PASS | 显式线路、绑定线路、无绑定不可用、OFFLINE 不可用、跨租户拒绝 |
| `WhConfigControllerTest` | 5 | PASS | 租户管理员不可改回调密钥、平台级写全局、脱敏值拒绝、空密钥拒绝 |
| `WhLineHealthServiceTest` | 3 | PASS | 状态机迁移、TCP 拨测成功、TCP 拨测失败降级 |
| `WhCallRecordServiceImplTest` | 2 | PASS | 分页查询不写库、批量删除先清理转写 |
| `WhCallbackSignatureTest` / `WhCallNoGeneratorTest` | 2 / 1 | PASS | 签名只匹配原始报文、秒/毫秒时间窗；通话号稳定唯一 |

`mvn test` 汇总：`Tests run: 42, Failures: 0, Errors: 0, Skipped: 0` → `BUILD SUCCESS`（55.6 s）。

---

## 4. 本轮用例执行结果（43 条）

> 执行载体：`/tmp/waihu-it/.../it/*IT.java`（H2 真实 SQL + 本地端口模拟）。`A`=接口/服务级，`U`=单元级，`E`=环境级注入。

### 4.1 通过（38 条）

| 用例 | 优先级 | 验证内容（实际断言） | 载体 |
|---|---|---|---|
| LN-A01 | P0 | 新增线路落 1 条档案 + 2 个号码、仅 1 个默认外显、id 返回字符串 | A |
| LN-A04 | P0 | 跨租户挂载主备组被拒（`不允许跨租户挂载主备组`） | A |
| LN-A07 | P0 | 列表/详情不含 `access_secret`，`protocolJson.secret` 返回 `******` | A |
| LN-A10 | P0 | 组内当前主线路停用被拒，`status` 保持 1 | A |
| LN-C05 | P0 | usage 落 `line_rate_id`/`line_unit_price`/`line_cost` 快照，改价后不漂移 | A |
| LN-F06 | P0 | 主线路 DEGRADED + 备线 HEALTHY + `failover_mode=AUTO` → 自动切备，事件 `SWITCH/SYSTEM` | A |
| LN-F07 | P0 | 主备均 OFFLINE → 仅告警不切换，无切换事件，`active_line_id` 不变 | A |
| LN-G01 | P0 | 显式 `line_id` 优先生效（`routeMode=EXPLICIT`），跨租户显式线路被拒 | A |
| LN-G05 | P0 | 绑定主备组时走组内 `active_line_id`（`routeMode=GROUP`） | A |
| LN-G08 | P0 | OFFLINE 线路 `available=false`，提示「线路当前离线」 | A |
| LN-G14 | P0 | `myLines` 只返回授权线路，且不含 `unitPrice/lineCost/rates` | A |
| LN-G15 | P0 | 切线路：OFFLINE 拒绝、未授权拒绝，当前线路不变 | A |
| BL-02 | P0 | `NO_ANSWER/BUSY/INVALID` → `billable_sec=0/slices=0/amount=0` | A |
| BL-03 | P0 | 3 秒接通 → `billable_sec=30`、5 片、0.06 | A |
| BL-09 | P0 | 同一 `call_record_id` 重复落账仍只有 1 条 usage，金额不变 | A |
| BL-10 | P0 | `call_time=2026-12-31 23:58` → `period=2026-12`、`usage_date=2026-12-31` | A |
| LN-A02 | P1 | 重复 `line_code` 被拒（服务层唯一性，见风险 R3） | A |
| LN-A03 | P1 | `provider` 与账号不一致被拒 | A |
| LN-A05 | P1 | 一次提交 2 个默认外显被拒 | A |
| LN-A11 | P1 | 已绑定线路删除被拒，返回 `SEAT#90001` 绑定清单 | A |
| LN-C01 | P1 | `billStep=60` 被强制纠正为 6（**无提示**，见观察 O2） | A |
| LN-C06 | P1 | 无线路费率：`line_rate_id=null`、`line_cost=0`，客户费正常出账 | A |
| LN-D01 | P1 | TCP 拨测成功：`SUCCESS`+`rttMs`，`wh_line_probe` 落 1 条，`target=127.0.0.1:port` | E |
| LN-D02 | P1 | 关闭端口：`FAIL/CONNECT_REFUSED`，`consecutive_fail+1` | E |
| LN-E01 | P1 | `UNKNOWN→HEALTHY`，写 1 条 `STATE_CHANGE(UNKNOWN→HEALTHY)`，`last_probe_time` 更新 | E |
| LN-E02 | P1 | 连续 3 次失败 → `DEGRADED`（`consecutive_fail=3`） | E |
| LN-E03 | P1 | 连续 5 次失败 → `OFFLINE` | E |
| LN-E05 | P1 | 心跳超时（`last_probe_time` 超 2×间隔）→ `OFFLINE`，错误码 `HEARTBEAT_TIMEOUT` | E |
| LN-E06 | P1 | `OFFLINE` 连续 3 次成功 → `RECOVERING` | E |
| LN-E07 | P1 | `RECOVERING` 且稳定满 `recover_stable_sec` → `HEALTHY` | E |
| LN-F01 | P1 | 人工切主：`active_line_id` 变更 + `SWITCH/MANUAL` 事件含 from/to/reason/operator | A |
| LN-F02 | P1 | 目标 `DEGRADED` 拒绝，提示含状态值 | A |
| LN-F05 | P1 | 冷却期内二次切换被拒（`切换冷却中`） | A |
| LN-F09 | P1 | 人工回切到健康且满足成功次数/稳定期的原主，事件 `FAILBACK` | A |
| LN-F10 | P1 | 未满稳定期自动回切不发生 | A |
| LN-G02 | P1 | 坐席绑定线路命中 `routeMode=BOUND` | A |
| LN-G09 | P1 | `DEGRADED` 放行且提示含「降级」 | A |
| LN-B04 | P2 | 默认外显号码删除被拒 | A |

### 4.2 失败（5 条，均为真实缺陷，非用例问题）

| 用例 | 断言预期 | 实际结果 | 结论 |
|---|---|---|---|
| BL-05 | 61 秒 = 11 片 × 0.012 = **0.132** | 落库 **0.13**（`amount decimal(12,2)`） | FAIL |
| BL-12 | `line.billing.step=60` 时 61 秒按 2 分钟计 **0.24** | 仍按 6 秒计 **0.13**（`billable_sec=61`） | FAIL |
| BL-01（0 秒边界） | 接通 0 秒 → 0 片 0 元 | `billable_sec=30`、5 片、**0.06** | FAIL |
| LN-D04 | HTTP 200 + 业务码 `40001` → `FAIL` | `SUCCESS`，健康置 `HEALTHY` | FAIL |
| LN-D05 | `line.probe.testCall.enabled=true` 后允许试呼 | 恒返回 `TEST_CALL_DISABLED` | FAIL |

---

## 5. 问题清单

### D1（S2｜资金）逐通金额被 2 位小数截断，6 秒口径精度丢失

- 现象：61 秒通话应计 `0.132`，`wh_billing_usage.amount` 只有 2 位小数 → 落库 `0.13`，每通少 0.002；片数越多、单价越小，累计偏差越大，小单场景月度偏差可超 1% 对账阈值。
- 复现：H2 中插入客户规则 `unit_price=0.12 / min_bill_sec=30 / bill_step_sec=6`，落账 61 秒话单，查 `wh_billing_usage.amount`。
- 影响：客户账单与线路成本无法同源核对（成本 `line_cost` 为 `decimal(12,6)` 保留 6 位，收入侧被截断），毛利失真；对账差异告警可能持续误报。
- 位置：`WhBillingService.java:183`（`amount.setScale(2, HALF_UP)`），DDL 未放宽 `wh_billing_usage.amount decimal(12,2)`（设计 §0.4-C2 已预警，本期未落地）。
- 建议：`amount` 放宽到 `decimal(12,6)`，出账/账单汇总时统一四舍五入一次；或明确「逐通 2 位、月度按片重算」并补对账口径。

### D2（S2｜可运维性）`line.billing.step=60` 回退开关失效

- 现象：配置置 60 后 61 秒话单仍按 6 秒计 `0.13`，`billable_sec=61`；`WhLineSettings.billingStep()` 正确返回 60，但结算处被硬编码回 6。
- 复现：`wh_config` 写 `line.billing.step=60` → 落账 61 秒话单 → 查 usage 金额与 `billable_sec`。
- 影响：AC-BL-09「一键回退旧口径、不发版」不可用；线上计费异常时应急回滚手段缺失。
- 位置：`WhBillingService.java:152-156`（`if (globalStep <= 0 || globalStep >= 60) globalStep = 6;`）与 `WhLineSettings.java:59-67` 的注释/语义冲突。

### D3（S2｜健康判定）HTTP 拨测只看 HTTP 状态码，业务失败被判成功

- 现象：拨测目标返回 `200` + `{"code":40001,"msg":"sign error"}`，结果为 `SUCCESS`，健康状态被置 `HEALTHY`；`401/404` 同样判成功（仅 `>=500` 判失败）。
- 复现：本地 HttpServer 返回 200+业务错误码，调用 `probe(lineId,"HTTP",...)`，读返回 `result/state`。
- 影响：鉴权失效/签名错误/欠费等「HTTP 通但业务不可呼」的线路被判健康，AUTO 主备切换不会触发，故障线路继续派单，属可用性风险。
- 位置：`WhLineHealthService.java:516-522`（`if (code < 500) outcome.success = true;`）；设计 §3.5/AC-LN-05 要求校验业务码。

### D4（S3｜功能未生效）试呼拨测开关 `line.probe.testCall.enabled` 未被读取

- 现象：配置置 `true` 后 `probeType=TEST_CALL` 仍恒返回 `FAIL/TEST_CALL_DISABLED`，且该次 FAIL 会把健康状态打成 `DEGRADED`。
- 复现：写配置 → `probe(lineId,"TEST_CALL",...,"13800000000")` → 看 `errorCode`。
- 影响：AC-LN-05 试呼能力不可用；更需注意「开关关闭时的试呼尝试会污染健康状态」。
- 位置：`WhLineHealthService.java:541-549`（永不读取 `WhLineSettings.testCallEnabled()`），开关定义见 `WhLineSettings.java:92-94`。

### D5（S3｜口径）接通但 0 秒的话单按最低 30 秒收费

- 现象：`status=CONNECTED, duration=0` → `billable_sec=30`、5 片、0.06。
- 影响：与 test-plan BL-01「0 秒 → 0 片 0 元」不一致；若存在误置 `CONNECTED` 的脏数据会虚增收入。
- 位置：`WhBillingService.java:162-174`；AC-BL-01 写「仅接通计费 + 最低 30 秒」，需产品确认 0 秒是否算接通。

### 风险观察（未计入缺陷，建议跟踪）

| 编号 | 观察 | 依据 | 建议 |
|---|---|---|---|
| O1 | `line_code`/`phone_no` **无数据库唯一键**，唯一性仅服务层先查后插，并发下可重复 | `15_line_capability.sql:52-58` 注释写明「唯一性由服务层校验」 | 至少加 `(line_code, delete_flag)` 生成列唯一键，或加分布式锁 |
| O2 | 费率 `billStep=60` 被静默纠正为 6，接口无任何提示 | `WhLineService.java:991-992` | 返回提示或直接 400，避免运营误以为已配 60 |
| O3 | 试呼/拨测失败会写健康状态（D4 放大），且 `applyProbeResult` 对 `TEST_CALL` 与真实拨测无区分 | `WhLineHealthService.java:202-228` | 试呼不参与健康判定，或仅在开关开启时参与 |

---

## 6. 未验证 / 阻塞清单（不得视为通过）

### 6.1 环境限制导致未验证

| 项 | 原因 |
|---|---|
| 真实 MySQL 8.0 上执行 `db/15_line_capability.sql`（含 `information_schema + PREPARE` 幂等加列、8 张表索引、`utf8mb4_0900_ai_ci` 排序） | MySQL `10.0.0.100:3306` 不可达；H2 无法执行该脚本语法 |
| 多租户隔离在真实租户插件下的 SQL 行为（LN-A13、无登录态定时任务 LN-E10） | 无登录态时租户插件直接 `ignoreTable=true`，H2 用例无法证明生产过滤正确 |
| 平台端鉴权（LN-A14）、角色/菜单权限、UI 页面（平台端线路页、工作台线路状态条） | 需真实登录态 + Redis 会话 + 前端联调；本环境无浏览器与后端服务 |
| 回调真实链路（签名头、时间戳窗口、Redis nonce 防重放、`/wh/call/cdr-callback` 迁出登录拦截） | 无 Redis、无运行中的服务；仅单测（Mock）覆盖，**真实 HTTP 回调未验证** |
| 真实线路商（ALI_CCC/TCCC/GENERIC_HTTP）拨号、CDR 回传、真实 RTT、并发/QPS 限流（LN-G12/G13） | 无线路商环境与账号 |
| 拨测并发上限（LN-D03）、巡检间隔生效（LN-D08）、5 分钟停端口演练（LN-E12） | 需定时任务长跑，未做时间维度演练；仅用状态机等价路径验证 |
| 线路商 6 秒单一口径对账（BL-14/BL-19）、账单汇总（BL-13）、迟到 CDR（BL-11）、历史不重算（BL-15） | 需账单/对账模块与真实线路商账单 |

### 6.2 功能未合入导致 BLOCKED

| 域 | 阻塞用例 |
|---|---|
| 任务执行闭环（04 契约） | TK-01～TK-31 全部（暂停/继续、自动分配、原子领取、重试、进度、`wh_task_dispatch_log` 均无代码） |
| 坐席授权（05 契约） | ST-01～ST-26 全部（`wh_seat*`、坐席号生成、技能组、并发、在线状态均无代码） |
| 线路相关的任务侧联动 | LN-G04（任务绑定选路）、AC-TK-07/08 |
| 通话侧端到端 | LN-G10 线路快照落库、LN-G11 回调不覆盖线路（**单测已通过**，接口链路未执行）、LN-G12/G13 并发/QPS |
| 回调安全 | BL-17 计费防篡改（`/wh/call/end` 仍采信客户端时长，C4 未变） |

> 其中 LN-G10 已做代码审查：`WhCallController.java:194-198` 在拨号时写 `line_id/line_code/route_mode`，且路由不可用时返回 4606；但未在真实 HTTP 链路执行，仍记 BLOCKED。

---

## 7. 复现方式

```bash
# 1) 取代码（注意：不能直接 clone bundle，父提交缺失）
git clone /workspace/waihu-dz06bn31 /tmp/waihu-test-line
cd /tmp/waihu-test-line
git fetch /trae/shared/agv2_9f661563cde1fa2e565471c5f9e705383eabf2e4/feature-line/line-capability.bundle \
  'refs/heads/dev/line-capability:refs/remotes/bundle/dev/line-capability'
git checkout -b dev/line-capability bundle/dev/line-capability   # HEAD=9a81188

# 2) 后端单测 + 打包（JDK17 + Maven，需代理）
cd jiuhuo-wh-platform && mvn -B test && mvn -B -DskipTests package

# 3) 前端
cd ../jiuhuo-wh-platform-web && npm ci && npm run build

# 4) 服务层集成（42 单测之外的本轮 43 条）
#    工作副本 /tmp/waihu-it 内含 h2/schema.sql、application-h2it.yml 与 it/*IT.java
cd /tmp/waihu-it/jiuhuo-wh-platform && mvn -B test -Dtest='*IT'
```

---

## 8. 准入建议

1. **修复后回归（阻断下一阶段）**
   - D1 金额精度：`wh_billing_usage.amount` 放宽到 6 位（或明确口径并补对账重算），回归 BL-05/BL-09/BL-13。
   - D2 回退开关：结算处尊重 `line.billing.step=60`，回归 BL-12。
   - D3 HTTP 业务码：按设计解析业务码（`code/result/success` 白名单），回归 LN-D04 与「假健康不触发切换」。
2. **建议同批修**：D4 试呼开关（并让试呼不污染健康状态）、D5 0 秒口径（产品确认）、O1 唯一键、O2 提示文案。
3. **下一阶段（P2）前置**：提供可用的 MySQL/Redis 与至少一条真实或可拨测的线路商通道，补齐第 6.1 节全部用例；线路商账单到位后做 BL-14/BL-19 三方对账。
4. **任务闭环 / 坐席授权**：代码合入并给出接口级测试环境后另开一轮，本期结论不覆盖这两块。
