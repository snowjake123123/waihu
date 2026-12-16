# 通话后处理自动化 接口契约设计（CDR → ASR → AI 小结 → ERP 写回）

> 适用版本：`waihu` main（基线 `dab9dff`），后端 `jiuhuo-wh-platform`、前端 `jiuhuo-wh-platform-web`。
> 性质：功能阶段的**契约级设计**（表结构 + 接口 + 权限码 + 前端改动 + 验收要点），不含实现代码。
> 关联：架构报告 R3（CDR 回调被登录拦截）、R4（回调无幂等）、G1；`03-line-design.md`（线路健康也依赖 CDR）。

---

## 0. 现状与缺口（代码实证）

| 环节 | 现状 | 证据 |
|---|---|---|
| 转写入口 | **仅手动**：`POST /wh/record/{id}/transcript`（手工导入录音）与 `/retry` 才发起 ASR | `service/impl/WhCallRecordServiceImpl.java:200-300`、`:290 startTranscribeAsync` |
| 转写执行 | 进程内异步 `startTranscribeAsync`，状态机 `PENDING/RUNNING/DONE/FAILED` 落在 `wh_transcript` | `WhCallRecordServiceImpl.java:344`；`wh_transcript.status` |
| 转写幂等 | 有基础：`uk_wh_transcript_tenant_call(tenant_id, call_record_id, delete_flag)` | `wh_transcript` DDL |
| 转写前置 | **必须有平台侧本地录音**：`whRecordingStore.isLocal(url)` 为假直接拒绝 | `WhCallRecordServiceImpl.java:284-287` |
| AI 分析 | **仅手动**：`POST /wh/analysis/generate/{recordId}`，状态落 `wh_call_analysis`（同样 `retry_count/last_error`） | `controller/WhAnalysisController.java:116` |
| AI 小结 | 存在 `wh_call_record.summary_code / summary_text`，由独立接口生成，**无自动串联** | `WhCallRecordServiceImpl.java:447` |
| ERP 写回 | **完全不存在**（全仓无 writeback 代码，仅只读选档 `/wh/selector/*`） | grep `writeback` 无业务命中 |
| 触发机制 | CDR 回调只做落库/状态更新，**不触发任何后处理** | `controller/WhCallController.java` cdr-callback |
| 重试/补偿 | 仅 `retry_count` 计数，无退避、无定时重扫、无死信、无卡死回收 | 无相关 job（仅 `WhRetentionJob`） |

**结论**：后处理三段（ASR、AI 小结、ERP 写回）各自「能手动跑一次」，但**没有被编排成流水线**：没有统一任务表、没有串联触发、没有重试退避、没有失败补偿、没有状态查询入口，且远程录音无法进入 ASR。本设计补的正是这层「编排」。

---

## 1. 设计要点（先定原则）

1. **一条通话 = 一条流水线**，拆成 3 个可独立重试的 stage：`ASR → SUMMARY → ERP_WRITEBACK`。任一 stage 失败不阻塞其它可用 stage（如 SUMMARY 失败仍可写回基础档案，按开关决定）。
2. **任务表驱动，不靠线程内存**：每次触发先落 `wh_postcall_task`，执行器只是消费者；进程重启、失败补偿、人工重试全部围绕这张表。
3. **幂等键固定为 `(tenant_id, call_record_id, stage)`**，唯一索引兜底；外部调用（ASR/AI/ERP）额外带 `Idempotency-Key` 头。
4. **录音本地化是 ASR 的前置子步骤**：`recording_url` 是远端地址时先下载进 `whRecordingStore`，失败则 stage 转 `FAILED(RECORDING_UNAVAILABLE)` 可重试。
5. **ERP 写回默认关闭**，且只写「白名单字段」，绝不写回金额/线路/内部评分。

---

## 2. 数据模型

### 2.1 新表 `wh_postcall_task`（流水线任务）

```sql
CREATE TABLE `wh_postcall_task` (
  `id` bigint NOT NULL COMMENT '主键',
  `call_record_id` bigint NOT NULL COMMENT '通话记录id',
  `task_no` varchar(40) NOT NULL COMMENT '任务编号 PC+yyyyMMdd+序号',
  `stage` varchar(20) NOT NULL COMMENT '阶段：ASR/SUMMARY/ERP_WRITEBACK',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RUNNING/SUCCESS/FAILED/SKIPPED/DEAD',
  `retry_count` int NOT NULL DEFAULT '0' COMMENT '已重试次数',
  `max_retry` int NOT NULL DEFAULT '5' COMMENT '最大重试次数',
  `next_retry_time` datetime DEFAULT NULL COMMENT '下次重试时间（指数退避）',
  `error_code` varchar(48) DEFAULT NULL COMMENT '错误码：RECORDING_UNAVAILABLE/ASR_FAILED/AI_FAILED/ERP_FAILED/TIMEOUT',
  `error_msg` varchar(500) DEFAULT NULL COMMENT '错误详情（截断）',
  `trigger_source` varchar(16) NOT NULL DEFAULT 'CALLBACK' COMMENT 'CALLBACK回调/MANUAL手动/SCHEDULE补偿',
  `start_time` datetime DEFAULT NULL COMMENT '开始执行时间',
  `finish_time` datetime DEFAULT NULL COMMENT '结束时间',
  `duration_ms` int DEFAULT NULL COMMENT '耗时ms',
  `idem_key` varchar(96) NOT NULL COMMENT '幂等键：recordId:stage',
  `input_json` json DEFAULT NULL COMMENT '输入快照（录音地址/转写版本/写回字段）',
  `output_json` json DEFAULT NULL COMMENT '输出摘要（外部任务id/写回结果）',
  `operator_id` bigint DEFAULT NULL COMMENT '手动触发人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_postcall_idem` (`tenant_id`,`idem_key`,`delete_flag`),
  UNIQUE KEY `uk_postcall_no` (`task_no`),
  KEY `idx_postcall_status` (`tenant_id`,`stage`,`status`,`next_retry_time`),
  KEY `idx_postcall_record` (`call_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='通话后处理流水线任务';
```

### 2.2 新表 `wh_postcall_attempt`（每次执行明细，排障用）

```sql
CREATE TABLE `wh_postcall_attempt` (
  `id` bigint NOT NULL COMMENT '主键',
  `task_id` bigint NOT NULL,
  `stage` varchar(20) NOT NULL,
  `attempt_no` int NOT NULL COMMENT '第几次执行（从1开始）',
  `status` varchar(16) NOT NULL COMMENT 'SUCCESS/FAILED',
  `error_code` varchar(48) DEFAULT NULL,
  `error_msg` varchar(500) DEFAULT NULL,
  `duration_ms` int DEFAULT NULL,
  `executor` varchar(64) DEFAULT NULL COMMENT '执行节点/线程，便于多实例排查',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_attempt_task` (`task_id`,`attempt_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='后处理执行明细';
```

### 2.3 新表 `wh_erp_writeback_log`（ERP 写回审计）

```sql
CREATE TABLE `wh_erp_writeback_log` (
  `id` bigint NOT NULL COMMENT '主键',
  `call_record_id` bigint NOT NULL,
  `target_type` varchar(20) NOT NULL COMMENT '写回对象：CUSTOMER/SUPPLIER/LOGISTICS/OTHER',
  `target_id` bigint NOT NULL COMMENT '档案id',
  `payload_json` json DEFAULT NULL COMMENT '实际写回的字段',
  `payload_hash` varchar(64) NOT NULL COMMENT '字段指纹，用于重复写回判定',
  `result` varchar(16) NOT NULL COMMENT 'SUCCESS/FAILED',
  `response_msg` varchar(500) DEFAULT NULL,
  `operator_id` bigint DEFAULT NULL COMMENT '手动写回人，自动为空',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_writeback_hash` (`tenant_id`,`call_record_id`,`payload_hash`),
  KEY `idx_writeback_target` (`target_type`,`target_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='ERP 档案写回审计';
```

### 2.4 存量表变更

```sql
-- 通话记录：后处理聚合状态 + 录音本地化标记
ALTER TABLE `wh_call_record`
  ADD COLUMN `recording_local` tinyint NOT NULL DEFAULT '0' COMMENT '录音是否已本地化（ASR 前置）' AFTER `recording_url`,
  ADD COLUMN `postcall_status` varchar(16) NOT NULL DEFAULT 'NONE' COMMENT 'NONE/PENDING/RUNNING/PARTIAL/SUCCESS/FAILED' AFTER `summary_text`,
  ADD COLUMN `postcall_update_time` datetime DEFAULT NULL COMMENT '后处理状态更新时间' AFTER `postcall_status`,
  ADD KEY `idx_record_postcall` (`tenant_id`,`postcall_status`,`postcall_update_time`);

-- 转写稿：串联小结所需版本与来源标记
ALTER TABLE `wh_transcript`
  ADD COLUMN `source` varchar(16) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/AUTO_PIPELINE' AFTER `asr_provider`,
  ADD COLUMN `transcript_version` int NOT NULL DEFAULT '1' COMMENT '转写版本，重新识别自增' AFTER `source`;
```

> `wh_call_analysis` 与 `wh_call_record.summary_*` 沿用现有结构，不新增字段；流水线只负责「按顺序触发」，结果仍写回这两处，保证现有复盘页零改动可用。

---

## 3. 流程设计

### 3.1 触发链

```
CDR 回调落库（wh_call_record.status=SUCCESS/FAILED，recording_url 有值）
   ↓ 同一事务外抛事件（事务提交后触发，避免回滚任务）
[编排器] 生成 3 条 wh_postcall_task（按开关决定哪些 stage 启用）
   ├─ ASR：postcall.autoTranscribe=true 且 有录音 → PENDING
   │        无录音 → SKIPPED(NO_RECORDING)；远端录音 → 先本地化再转写
   ├─ SUMMARY：依赖 ASR=SUCCESS 且 postcall.autoSummary=true → 初始 BLOCKED（不落表，由 ASR 完成后创建）
   └─ ERP_WRITEBACK：postcall.erpWriteback.enabled=true → 初始 BLOCKED（由 SUMMARY 完成或 ASR 完成创建）
   ↓
[执行器] 每 10s 扫 PENDING（或事件直投）+ 每 5min 扫 FAILED 到点补偿
   ↓
ASR SUCCESS → 创建 SUMMARY 任务 → SUMMARY SUCCESS → 创建 ERP_WRITEBACK 任务 → 汇总 postcall_status
```

**关键规则**

- **串行依赖**：`SUMMARY` 必须等 `ASR=SUCCESS`；`ERP_WRITEBACK` 等 `SUMMARY`（若 ASR 完成但 SUMMARY 关闭或连续失败，则按 `erp.requireSummary=false` 允许仅写基础字段）。
- **事务边界**：CDR 回调事务提交后再 enqueue（`TransactionSynchronization.afterCommit`），避免「回调回滚但任务已派发」。
- **线程池**：ASR 与 AI 各自独立线程池（ASR 默认 4、AI 默认 2），互不抢占；队列满时任务保持 PENDING 由扫描器重试，**不丢任务**。

### 3.2 幂等

| 层级 | 机制 |
|---|---|
| 任务级 | `uk_postcall_idem(tenant_id, idem_key)`，`idem_key = recordId + ':' + stage`；重复回调 `INSERT ... ON DUPLICATE KEY UPDATE` 不新增任务 |
| 转写级 | 沿用 `uk_wh_transcript_tenant_call`；`transcript_version` 自增，重识别不产生多条 |
| 小结级 | 以 `transcript_version` 为输入指纹，版本未变则跳过（`SKIPPED(NO_CHANGE)`） |
| ERP 写回级 | `payload_hash = md5(targetType|targetId|规范化字段JSON)`，`uk_writeback_hash` 保证同一份内容不重复写；内容变化才二次写 |
| 外部调用 | ASR/AI/ERP 请求头带 `Idempotency-Key: {tenantId}-{recordId}-{stage}-{attemptNo}` |

### 3.3 重试与失败补偿

| 项 | 规则 |
|---|---|
| 退避序列 | `1m → 5m → 15m → 1h → 6h`（`next_retry_time = now + seq[min(retry_count,4)]`） |
| 最大重试 | 默认 5 次（`postcall.maxRetry`），超过置 `DEAD` |
| 死信处理 | `DEAD` 需人工在运维页点「重试」或「忽略」（忽略置 `SKIPPED` 并记原因） |
| 卡死回收 | `RUNNING` 且 `start_time` 超 30min → 重置为 `PENDING` 并 `retry_count+1`，写 attempt 记录 `TIMEOUT` |
| 不可重试错误 | `RECORDING_NOT_FOUND`、`TARGET_NOT_EXIST`（ERP 档案已删除）直接 `SKIPPED/FAILED` 终态，不浪费重试 |
| 补偿扫描 | `WhPostcallCompensateJob` 每 5min：`FAILED AND next_retry_time<=now` + `RUNNING超时` + `PENDING超过10min未执行` |
| 限流保护 | 同一通话同 stage 单实例互斥（`UPDATE ... WHERE status='PENDING'` 抢占），多实例部署天然安全 |

### 3.4 与现有手动接口的关系

- 现有 `/wh/record/{id}/transcript`、`/retry`、`/wh/analysis/generate/{id}` **保持不变**，内部改为「创建/复用流水线任务」，避免两套执行路径。
- 手动触发优先级高于自动：若任务已是 `DEAD`，手动重试会重置 `retry_count=0` 并立即执行。

---

## 4. 接口契约

> 全部 `POST/GET + JSON`，`BaseResult` 包装，ID 出参字符串；租户隔离由插件保证。

### 4.1 状态查询

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| P1 | GET | `/wh/record/{id}/postcall` | `menu.workbench.record` | 单通话后处理状态（三 stage + 时间线） |
| P2 | POST | `/wh/record/postcall/batch` | `menu.workbench.record` | 列表页批量状态（`recordIds`，防 N+1） |
| P3 | POST | `/wh/platform/postcall/page` | `menu.platform.postcall` | 运维队列（按 stage/status/时间/错误码筛） |
| P4 | GET | `/wh/platform/postcall/statistics` | `menu.platform.postcall` | 成功率/平均耗时/失败 TOP 错误码 |

**P1 出参**

```json
{ "code": 200, "data": {
  "recordId": "2123...900", "callNo": "WH20261216000123",
  "postcallStatus": "PARTIAL",
  "recording": { "url": "https://.../a.mp3", "local": true, "durationSec": 86 },
  "stages": [
    { "stage": "ASR", "status": "SUCCESS", "retryCount": 0, "durationMs": 12400,
      "startTime": "2026-12-16 10:01:02", "finishTime": "2026-12-16 10:01:14",
      "output": { "transcriptVersion": 1, "charCount": 1832 } },
    { "stage": "SUMMARY", "status": "SUCCESS", "retryCount": 1, "durationMs": 3200,
      "output": { "summaryCode": "SM-20261216-0021" } },
    { "stage": "ERP_WRITEBACK", "status": "FAILED", "retryCount": 2,
      "errorCode": "ERP_FAILED", "errorMsg": "ERP 接口超时(30s)",
      "nextRetryTime": "2026-12-16 10:21:00" }
  ],
  "timeline": [ { "time": "2026-12-16 10:01:02", "event": "ASR_START" } ] } }
```

`P4` 出参：`{ "asr": {"total":1200,"success":1176,"failed":24,"successRate":98.0,"avgMs":11800}, "summary": {...}, "erp": {...}, "topErrors":[{"code":"ERP_FAILED","count":12}] }`

### 4.2 手动操作

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| P5 | POST | `/wh/record/{id}/postcall/retry` | `btn.workbench.record.postcall` | 重试指定 stage（`stage` 可选，默认失败 stage） |
| P6 | POST | `/wh/record/{id}/postcall/skip` | `btn.workbench.record.postcall` | 跳过指定 stage（`reason` 必填，写审计） |
| P7 | POST | `/wh/platform/postcall/retry/batch` | `btn.platform.postcall` | 批量重试（运维按筛选，最多 500 条） |

`P5` 入参：`{ "stage": "ERP_WRITEBACK" }`；出参 `{ "taskId": "...", "status": "PENDING" }`。
错误码：`4901` 无该 stage 任务 / `4902` 当前状态不可重试（SUCCESS）/ `4903` 录音不存在。

### 4.3 配置

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| P8 | GET | `/wh/platform/postcall/config` | `menu.platform.config` | 读开关与参数 |
| P9 | POST | `/wh/platform/postcall/config` | `btn.platform.config` | 写开关（平台级，可覆盖到租户） |

配置项（`wh_config`）：

| key | 默认 | 说明 |
|---|---|---|
| `postcall.autoTranscribe` | `true` | CDR 落库后自动转写 |
| `postcall.autoSummary` | `true` | 转写完成自动生成小结 |
| `postcall.erpWriteback.enabled` | **`false`** | 自动写回 ERP 档案（默认关） |
| `postcall.erp.requireSummary` | `true` | 写回前是否必须有小结 |
| `postcall.maxRetry` | `5` | 最大重试次数 |
| `postcall.asr.concurrency` | `4` | ASR 并发 |
| `postcall.ai.concurrency` | `2` | AI 并发 |
| `postcall.onlyConnected` | `true` | 仅对「已接通」通话跑后处理 |

### 4.4 ERP 写回契约（对外）

- 写回内容白名单（**永久排除**金额、评分、线路、内部备注）：

| 字段 | 示例 | 说明 |
|---|---|---|
| `followType` | `OUTBOUND` | 跟进方式 |
| `followTime` | `2026-12-16 10:00:00` | 通话开始时间 |
| `followResult` | `CONNECTED` | 结果枚举（与 ERP 字典对齐） |
| `followRemark` | 「客户询问运费，已报价；约定明日回访」 | 来自 AI 小结的**纯文本结论**，不超过 500 字 |
| `nextFollowTime` | `2026-12-17 10:00:00` | AI 抽取的待办时间（可空） |
| `recordingUrl` | `https://...` | 可选，按 `postcall.erp.pushRecording` 开关 |

- 调用方式：`POST {erp.baseUrl}/wh/writeback/follow`，头 `Authorization: {ERP 服务令牌}` + `Idempotency-Key`；超时 10s，重试 3 次（与流水线重试解耦）。
- 返回码约定：`200 成功`、`409 已存在（视为成功）`、`4xx 参数错误（不可重试）`、`5xx 可重试`。

---

## 5. 前端改动

| 位置 | 改动 |
|---|---|
| `views/workbench/record/index.vue` | 列表加「后处理」列（状态点：运行中/完成/部分失败/失败），失败可 hover 看原因；详情抽屉加「后处理」Tab：三阶段时间线 + 每阶段耗时/重试/错误 + 「重试」按钮 |
| 新增 `components/PostcallTimeline.vue` | 通用时间线组件（阶段、状态、耗时、输出摘要、错误、下次重试时间） |
| `views/workbench/record` 录音区 | 远端录音未本地化时显示「转写需先下载录音」，提供「立即下载并转写」按钮（调 P5 `stage=ASR`） |
| 新增 `views/platform/postcall/index.vue` | 运维页：失败队列（按 stage/错误码分组）、批量重试、成功率看板、配置抽屉 |
| `api/wh/postcall.js`（新增） | 导出 P1–P9；页面禁止拼 URL |

交互约束：
- 轮询：详情页 5s 轮询 P1，`SUCCESS/SKIPPED/DEAD` 终态后停止；列表页用 P2 批量，30s 刷新。
- 「跳过」需二次确认 + 填原因，写 `wh_operation_audit`。
- 平台运维页默认只显示 `FAILED/DEAD`，避免误操作正常任务。

---

## 6. 兼容、灰度与回滚

| 项 | 策略 |
|---|---|
| 存量通话 | 不回刷历史；提供 `POST /wh/platform/postcall/backfill`（按时间范围，限流 100 条/批，可随时中止） |
| 开关灰度 | 三个开关均按租户覆盖（`wh_config.tenant_id`）；先开 `autoTranscribe`，稳定后再开 `autoSummary`，`erpWriteback` 最后且默认关 |
| 手动接口 | 行为不变（内部改走任务表），前端无需改 |
| 回滚 | 全部新增表 + 可空列；开关置 false 即停止自动链路，手动接口仍可用；回滚旧镜像不影响已落任务（停扫即可） |
| 成本控制 | ASR/AI 按次计费，`postcall.onlyConnected=true` + 时长门槛 `postcall.minDurationSec`（默认 5s）避免为 0 秒话单付费 |

---

## 7. 验收要点

| # | 场景 | 预期 |
|---|---|---|
| C1 | CDR 回调带远端录音 | 自动创建 ASR 任务 → 先下载本地化 → 转写成功 → 自动生成小结 → `postcall_status=SUCCESS` |
| C2 | 同一 CDR 回调重复推送 3 次 | 只生成 1 条 ASR 任务（`uk_postcall_idem`），转写稿不重复 |
| C3 | 未接通话单 | 按 `onlyConnected=true` 直接 `SKIPPED`，不调 ASR、不计 AI 费用 |
| C4 | ASR 服务超时 | `FAILED(ASR_FAILED)`，`next_retry_time=+1min`；依次 5m/15m/1h/6h；第 6 次后 `DEAD` |
| C5 | ASR 成功后 AI 失败 | SUMMARY 独立重试，不影响 ASR；`postcall_status=PARTIAL` |
| C6 | 进程在 RUNNING 时被杀 | 30min 后补偿任务重置为 PENDING 并重试，最终成功 |
| C7 | ERP 写回开关关闭 | 不创建 ERP stage，`postcall_status` 只反映前两段 |
| C8 | 同一内容重复写回 | `uk_writeback_hash` 拦截，第二次直接 `SKIPPED(NO_CHANGE)`，ERP 侧无重复跟进记录 |
| C9 | ERP 返回 409 | 视为成功（幂等），`result=SUCCESS` 并记 `response_msg` |
| C10 | 手动「跳过 ERP 写回」 | 状态 `SKIPPED`，审计有操作人与原因，运维页可见 |
| C11 | 后台批量查询 50 条 | `P2` 单次返回，SQL 不出现 N+1（慢日志确认 < 200ms） |
| C12 | 多实例部署 | 同 stage 不重复执行（抢占 `UPDATE ... status` 受影响行数 = 1） |
