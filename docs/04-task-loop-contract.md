# 任务执行闭环 接口契约设计（暂停/继续 · 自动分配 · 重试 · 进度统计）

> 适用版本：`waihu` main（基线 `dab9dff`），后端 `jiuhuo-wh-platform`、前端 `jiuhuo-wh-platform-web`。
> 性质：功能阶段的**契约级设计**（表结构 + 接口 + 权限码 + 前端改动 + 验收要点），不含实现代码。
> 关联：`03-line-design.md`（线路能力）、架构报告 §7.2 缺口 G1（通话无 `task_id`）。

---

## 0. 现状与缺口（代码实证）

| 项 | 现状 | 证据 |
|---|---|---|
| 任务状态 | 仅 `PENDING / DIALING / DONE / CLOSED` 四态，**无 PAUSED** | `db/02_schema.sql` `wh_call_task.status` 注释；`WhCallTaskServiceImpl` 中 `task.setStatus("PENDING")`、`"CLOSED"` |
| 任务接口 | `page / create / update / detail / {id}/customers / close / reopen / delete / import/preview / import/template`，共 10 个 | `controller/WhCallTaskController.java:51-194` |
| 名单状态 | `wh_call_task_customer.dial_status`：`PENDING/DIALING/CONNECTED/UNREACHED` | `db/02_schema.sql` |
| 进度 | 只有 3 个冗余计数列 `total_count / called_count / connected_count`，**无明细统计接口** | `wh_call_task` DDL |
| 自动分配 | **不存在**。名单归属靠导入时的 `owner_user_id`（任务级归属坐席），不支持「池化 + 按坐席拉取」 | `WhCallTaskServiceImpl` create/import 逻辑 |
| 重试 | **不存在**。`UNREACHED` 即终态，无重试次数、间隔、计划 | 全仓无 retry 相关字段/逻辑 |
| 并发安全 | 无领取锁，「坐席拉取下一条」在多坐席并发时必然重复派单 | 无 `lock_by`/`version` 字段 |
| 通话回挂任务 | 通话记录**无 `task_id`**，只能靠 `wh_call_task_customer.call_record_id` 反查 | 架构报告 G1 |

**结论**：任务闭环目前只覆盖「建单 → 导入 → 关单」，缺「执行期」的全部能力。本期按**最小闭环**补齐：暂停/继续、自动分配（含原子领取）、重试、进度统计，并顺带补齐 G1（通话记录回挂任务）。

---

## 1. 数据模型

### 1.1 `wh_call_task` 扩展（6 列 + 1 乐观锁）

```sql
ALTER TABLE `wh_call_task`
  ADD COLUMN `assign_mode`      varchar(16) NOT NULL DEFAULT 'MANUAL' COMMENT '分配模式：MANUAL手工/AUTO自动/CLAIM抢单' AFTER `status`,
  ADD COLUMN `assign_strategy`  varchar(24) DEFAULT NULL COMMENT '自动分配策略：ROUND_ROBIN轮询/LOAD_BALANCE按负载/SKILL技能组匹配' AFTER `assign_mode`,
  ADD COLUMN `retry_max`        int NOT NULL DEFAULT '0' COMMENT '单条名单最大重试次数，0=不重试' AFTER `assign_strategy`,
  ADD COLUMN `retry_interval_sec` int NOT NULL DEFAULT '1800' COMMENT '重试间隔（秒），到点才可再次进入待拨' AFTER `retry_max`,
  ADD COLUMN `retry_only_unreached` tinyint NOT NULL DEFAULT '1' COMMENT '仅对 UNREACHED 重试 1是 0包含全部失败' AFTER `retry_interval_sec`,
  ADD COLUMN `paused_time`      datetime DEFAULT NULL COMMENT '最近暂停时间' AFTER `plan_time`,
  ADD COLUMN `pause_reason`     varchar(255) DEFAULT NULL COMMENT '暂停原因' AFTER `paused_time`,
  ADD COLUMN `next_dispatch_time` datetime DEFAULT NULL COMMENT '下次可派单时间（限流/冷却）' AFTER `pause_reason`,
  ADD COLUMN `pending_count`    int NOT NULL DEFAULT '0' COMMENT '待拨数（含待重试）' AFTER `total_count`,
  ADD COLUMN `unreached_count`  int NOT NULL DEFAULT '0' COMMENT '未接通数' AFTER `connected_count`,
  ADD COLUMN `retry_pending_count` int NOT NULL DEFAULT '0' COMMENT '待重试数' AFTER `unreached_count`,
  ADD COLUMN `version`          int NOT NULL DEFAULT '0' COMMENT '乐观锁版本',
  ADD KEY `idx_task_status_dispatch` (`tenant_id`,`status`,`next_dispatch_time`),
  ADD KEY `idx_task_owner_status` (`owner_user_id`,`status`);
```

> 状态机变更（新增 `PAUSED`）：`PENDING → DIALING ⇄ PAUSED → DONE`，`CLOSED` 为终态可从任意非终态进入；`reopen` 把 `CLOSED → PENDING`（现有行为保持不变）。

### 1.2 `wh_call_task_customer` 扩展（分配 + 重试 + 领取锁）

```sql
ALTER TABLE `wh_call_task_customer`
  ADD COLUMN `assign_user_id`   bigint DEFAULT NULL COMMENT '分配给的坐席id，空=未分配' AFTER `dial_status`,
  ADD COLUMN `assign_user_name` varchar(50) DEFAULT NULL COMMENT '坐席姓名快照' AFTER `assign_user_id`,
  ADD COLUMN `assign_time`      datetime DEFAULT NULL COMMENT '分配时间' AFTER `assign_user_name`,
  ADD COLUMN `attempt_count`    int NOT NULL DEFAULT '0' COMMENT '已尝试次数（含首次）' AFTER `assign_time`,
  ADD COLUMN `last_attempt_time` datetime DEFAULT NULL COMMENT '最近一次拨打时间' AFTER `attempt_count`,
  ADD COLUMN `next_retry_time`  datetime DEFAULT NULL COMMENT '下次可重试时间，空=不重试' AFTER `last_attempt_time`,
  ADD COLUMN `fail_code`        varchar(32) DEFAULT NULL COMMENT '失败码：NO_ANSWER/BUSY/INVALID/REJECT/LINE_ERROR' AFTER `fail_reason`,
  ADD COLUMN `lock_by`          bigint DEFAULT NULL COMMENT '领取锁持有坐席，防并发重复派单' AFTER `fail_code`,
  ADD COLUMN `lock_time`        datetime DEFAULT NULL COMMENT '加锁时间，超时自动释放' AFTER `lock_by`,
  ADD UNIQUE KEY `uk_task_phone` (`task_id`,`phone`,`delete_flag`),
  ADD KEY `idx_customer_pick` (`tenant_id`,`task_id`,`dial_status`,`next_retry_time`),
  ADD KEY `idx_customer_assign` (`assign_user_id`,`dial_status`),
  ADD KEY `idx_customer_lock` (`lock_by`,`lock_time`);
```

> `uk_task_phone` 是本次新增的**去重约束**：现有导入允许同任务同号码重复（架构报告 M2 提到唯一键与逻辑删除的冲突），需先跑一遍清洗脚本再建索引（见 §6）。

### 1.3 新表 `wh_task_dispatch_log`（分配/重试/状态流转审计）

```sql
CREATE TABLE `wh_task_dispatch_log` (
  `id` bigint NOT NULL COMMENT '主键',
  `task_id` bigint NOT NULL COMMENT '任务id',
  `customer_id` bigint DEFAULT NULL COMMENT '名单id，状态流转时为空',
  `action` varchar(24) NOT NULL COMMENT 'ACTION：ASSIGN分配/PICK领取/RETRY重试/PAUSE暂停/RESUME继续/CLOSE关闭',
  `from_status` varchar(20) DEFAULT NULL COMMENT '变更前状态',
  `to_status` varchar(20) DEFAULT NULL COMMENT '变更后状态',
  `user_id` bigint DEFAULT NULL COMMENT '涉及的坐席',
  `user_name` varchar(50) DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL COMMENT '原因/备注',
  `source` varchar(16) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/AUTO/SYSTEM',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_log_task_time` (`tenant_id`,`task_id`,`create_time`),
  KEY `idx_log_user_time` (`user_id`,`create_time`),
  KEY `idx_log_action` (`action`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼任务分配与状态流转日志';
```

### 1.4 新表 `wh_task_progress_snapshot`（进度趋势，供看板）

```sql
CREATE TABLE `wh_task_progress_snapshot` (
  `id` bigint NOT NULL COMMENT '主键',
  `task_id` bigint NOT NULL,
  `snap_time` datetime NOT NULL COMMENT '快照时间（整点/整十分钟）',
  `total_count` int NOT NULL DEFAULT '0',
  `pending_count` int NOT NULL DEFAULT '0',
  `called_count` int NOT NULL DEFAULT '0',
  `connected_count` int NOT NULL DEFAULT '0',
  `unreached_count` int NOT NULL DEFAULT '0',
  `retry_pending_count` int NOT NULL DEFAULT '0',
  `connect_rate` decimal(5,2) NOT NULL DEFAULT '0.00' COMMENT '接通率%',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_snap` (`task_id`,`snap_time`),
  KEY `idx_snap_tenant_time` (`tenant_id`,`snap_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务进度快照';
```

### 1.5 通话记录回挂任务（补齐 G1）

```sql
ALTER TABLE `wh_call_record`
  ADD COLUMN `task_id`   bigint DEFAULT NULL COMMENT '来源外呼任务id' AFTER `target_id`,
  ADD COLUMN `task_name` varchar(100) DEFAULT NULL COMMENT '任务名称快照' AFTER `task_id`,
  ADD KEY `idx_record_task` (`tenant_id`,`task_id`,`call_time`);
```

---

## 2. 接口契约

> 统一风格：`POST + JSON`、分页 `pageNum/pageSize`、返回 `{total, list}`、ID 出参字符串；错误沿用 `BaseResult` 业务码。全部接口需登录态，并在服务层校验任务所属租户/组织（数据范围沿用 `WhDataScopeHelper`）。

### 2.1 任务执行控制

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| T1 | POST | `/wh/task/pause/{id}` | `btn.workbench.task.pause` | 暂停：`PENDING/DIALING → PAUSED`，停止派单 |
| T2 | POST | `/wh/task/resume/{id}` | `btn.workbench.task.resume` | 继续：`PAUSED → PENDING`，重算 `next_dispatch_time` |
| T3 | POST | `/wh/task/close/{id}` | `btn.workbench.task.close` | 关闭（现有，补审计） |
| T4 | POST | `/wh/task/reopen/{id}` | `btn.workbench.task.reopen` | 重开（现有，补审计） |

**T1 入参/出参**

```json
// 请求
{ "reason": "客户要求下午再打" }
// 响应
{ "code": 200, "data": { "taskId": "2123...001", "status": "PAUSED", "pausedTime": "2026-12-16 10:12:03",
                          "pendingCount": 328, "calledCount": 172 } }
```

错误码：`4701` 任务不存在 / `4702` 状态不允许该操作（如对 `CLOSED` 暂停）/ `4703` 无权限（非归属坐席且非主管）。

**状态机约束（服务端强校验）**

| 当前态 | pause | resume | close | reopen |
|---|---|---|---|---|
| PENDING | ✅ →PAUSED | ❌ | ✅ →CLOSED | ❌ |
| DIALING | ✅ →PAUSED | ❌ | ✅ →CLOSED | ❌ |
| PAUSED | ❌（幂等返回当前态） | ✅ →PENDING | ✅ →CLOSED | ❌ |
| DONE | ❌ | ❌ | ✅ | ❌ |
| CLOSED | ❌ | ❌ | ❌（幂等） | ✅ →PENDING |

### 2.2 自动分配

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| T5 | POST | `/wh/task/assign` | `btn.workbench.task.assign` | 批量分配名单给坐席（手工/自动） |
| T6 | POST | `/wh/task/assign/preview` | `btn.workbench.task.assign` | 预览分配结果（不落库） |
| T7 | POST | `/wh/task/pick` | （登录即可） | **坐席原子领取下一条**，闭环核心 |
| T8 | POST | `/wh/task/{id}/assign/reset` | `btn.workbench.task.assign` | 回收未拨打名单重新分配 |

**T5 入参**

```json
{ "taskId": "2123...001",
  "mode": "AUTO",                       // MANUAL | AUTO
  "strategy": "LOAD_BALANCE",           // ROUND_ROBIN | LOAD_BALANCE | SKILL
  "userIds": ["1900...021","1900...022"],// MANUAL 必填；AUTO 时作为候选池
  "batchSize": 200,                     // 本次分配条数，0=按人均均分
  "onlyUnassigned": true,               // 只分配未分配的
  "overwriteAssigned": false            // 是否覆盖已分配未拨打的
}
```

**T5 出参**

```json
{ "code": 200, "data": {
  "taskId": "2123...001", "assigned": 200, "skipped": 12,
  "detail": [ { "userId": "1900...021", "userName": "张三", "count": 100 },
              { "userId": "1900...022", "userName": "李四", "count": 100 } ],
  "unassignedRemain": 128 } }
```

**分配算法（服务端实现约束）**

| 策略 | 规则 |
|---|---|
| `ROUND_ROBIN` | 按 `userIds` 顺序循环发牌，忽略当前负载 |
| `LOAD_BALANCE`（默认） | 目标 = 当前坐席「未完成名单数」升序；每分配 1 条后重排；权重上限 `batchSize/userIds.size()` 向下取整 + 余数补前 N 人 |
| `SKILL` | 按名单 `source_type` 或任务 `skill_group_id` 匹配坐席技能组（依赖 05 设计中的 `wh_seat_skill`），无匹配回落 `LOAD_BALANCE` |

- 分配必须在**单事务**内完成：更新 `wh_call_task_customer.assign_*` + 任务 `pending_count` + 写 `wh_task_dispatch_log`。
- 并发保护：`UPDATE ... WHERE task_id=? AND version=?`，失败重试 1 次后返回 `4704 并发冲突，请重试`。

**T7 入参/出参（坐席拉取）**

```json
// 请求：{ "taskId": "2123...001" }  或  { "mode": "ANY" } 从当前坐席所有任务里取
// 响应
{ "code": 200, "data": {
  "customerId": "2123...889", "customerName": "上海某某物流", "contactName": "王经理",
  "phone": "13800001111", "taskId": "2123...001", "taskName": "12月老客回访",
  "attemptCount": 1, "sourceType": "CUSTOMER", "sourceId": "1900...777" } }
// 无可拨打：{ "code": 4705, "message": "当前没有可拨打的名单" }
```

**原子领取 SQL 语义**（防重复派单）

```sql
UPDATE wh_call_task_customer
   SET lock_by = #{userId}, lock_time = NOW(), dial_status = 'DIALING'
 WHERE id = (SELECT id FROM (
        SELECT id FROM wh_call_task_customer
         WHERE task_id = #{taskId} AND delete_flag = 0
           AND (assign_user_id = #{userId} OR assign_user_id IS NULL)
           AND dial_status = 'PENDING'
           AND (next_retry_time IS NULL OR next_retry_time <= NOW())
           AND (lock_by IS NULL OR lock_time < DATE_SUB(NOW(), INTERVAL 2 MINUTE))
         ORDER BY next_retry_time IS NULL DESC, next_retry_time, id
         LIMIT 1) t)
   AND (lock_by IS NULL OR lock_time < DATE_SUB(NOW(), INTERVAL 2 MINUTE));
```

> 领取锁超时 2 分钟自动释放（坐席掉线兜底）；`dial_status=DIALING` 超过 10 分钟未回 CDR 时，由重试扫描任务判定为 `UNREACHED` 并进入重试队列。

### 2.3 重试

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| T9 | POST | `/wh/task/{id}/retry` | `btn.workbench.task.retry` | 手动触发重试（按筛选条件） |
| T10 | POST | `/wh/task/{id}/retry/policy` | `btn.workbench.task.retry` | 修改重试策略 |
| T11 | POST | `/wh/task/retry/scan` | 内部（定时任务调用，不暴露前端） | 扫描到点重试的名单，重置为 PENDING |

**T9 入参**

```json
{ "taskId": "2123...001",
  "scope": "FILTER",                    // ALL | FILTER | IDS
  "customerIds": ["..."],               // scope=IDS
  "failCodes": ["NO_ANSWER","BUSY"],     // scope=FILTER
  "maxRetry": 2,                         // 覆盖任务默认值，可空
  "resetAttempt": false }                // 是否重置已尝试次数
```

**出参**：`{ "requeued": 84, "skipped": 6, "skippedReason": { "已达最大重试次数": 5, "已接通": 1 } }`

**重试规则（服务端）**

1. 仅 `dial_status=UNREACHED` 且 `attempt_count < retry_max` 可重试（`retry_only_unreached=0` 时含 `INVALID/BUSY`）。
2. `next_retry_time = last_attempt_time + retry_interval_sec`；`scope=IDS` 的手动重试可立即生效（`next_retry_time=NOW()`）。
3. 重试不改 `assign_user_id`（保持原坐席），除非任务 `assign_mode=AUTO` 且原坐席已下线 → 清空分配回到池中。
4. 每次重试写 `wh_task_dispatch_log(action=RETRY)`，`attempt_count+1`。
5. 达到 `retry_max` 后 `dial_status` 保持 `UNREACHED` 且 `next_retry_time=NULL`（终态）。

### 2.4 进度统计

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| T12 | GET | `/wh/task/{id}/progress` | `menu.workbench.task` | 单任务实时进度 |
| T13 | POST | `/wh/task/progress/batch` | `menu.workbench.task` | 列表页批量进度（避免 N+1） |
| T14 | GET | `/wh/task/{id}/progress/trend` | `menu.workbench.task` | 进度趋势（读快照表） |

**T12 出参**

```json
{ "code": 200, "data": {
  "taskId": "2123...001", "status": "DIALING",
  "total": 500, "pending": 328, "dialing": 3, "connected": 105, "unreached": 64,
  "retryPending": 41, "assigned": 168, "unassigned": 332,
  "connectRate": 62.13, "callRate": 34.4,
  "avgDurationSec": 86, "todayCalled": 95,
  "estimateFinishMinutes": 74,
  "byUser": [ { "userId": "...", "userName": "张三", "assigned": 100, "called": 62, "connected": 40, "connectRate": 64.5 } ],
  "updatedAt": "2026-12-16 10:15:00" } }
```

口径定义（写入接口文档，避免前端各算各的）：

| 指标 | 公式 |
|---|---|
| `pending` | `dial_status='PENDING' AND next_retry_time IS NULL OR <= NOW()` |
| `retryPending` | `dial_status='PENDING' AND next_retry_time > NOW()` |
| `connectRate` | `connected / (connected + unreached) × 100`（分母为已拨打完结数） |
| `callRate` | `(connected + unreached) / total × 100` |
| `estimateFinishMinutes` | `pending / max(近 30 分钟平均每分钟拨打数, 1)` |

> 实现建议：`T12` 用一条 `GROUP BY dial_status` 聚合 + 一次 `byUser` 聚合，**禁止在循环里查**（现有 `closeStaleDialing` 在分页读路径写库的反面教材，见架构报告 R8）。

### 2.5 权限码汇总

| 权限码 | 端 | 说明 |
|---|---|---|
| `menu.workbench.task` | 工作台 | 任务菜单与进度查看 |
| `btn.workbench.task.create` / `.edit` / `.close` / `.reopen` / `.delete` | 工作台 | 现有操作补码 |
| `btn.workbench.task.pause` / `.resume` | 工作台 | 新增 |
| `btn.workbench.task.assign` | 工作台 | 分配/回收 |
| `btn.workbench.task.retry` | 工作台 | 重试与策略 |
| `btn.workbench.task.import` | 工作台 | 导入（现无码，一并补齐） |

> 注意：前端 `utils/perm.js` 的 `PERM_TREE` 与后端 `wh_role_permission` 目前各存一份（架构报告 R15），本期新增 6 个码需**同步改两处**；建议顺手把工作台 10 个页面补上 `permKey`（QF4）。

---

## 3. 前端改动

### 3.1 页面与组件

| 位置 | 改动 |
|---|---|
| `views/workbench/task/index.vue`（1,691 行 → 拆分） | 顶部加「进度卡」（进度条 + 6 个指标 + 预计完成）；列表加「进度」列与「重试待处理」列；行操作加 暂停/继续、分配、重试；筛选加「分配状态」 |
| 新增 `views/workbench/task/components/TaskProgressCard.vue` | 订阅 `T12`，30s 轮询（页面可见时才轮询，`document.visibilityState`） |
| 新增 `views/workbench/task/components/TaskAssignDrawer.vue` | 分配模式/策略/坐席多选/条数；先调 `T6` 预览再 `T5` 落库 |
| 新增 `views/workbench/task/components/TaskRetryDrawer.vue` | 重试策略（最大次数、间隔、仅未接通）+ 按失败码手动重试 |
| `views/workbench/home/index.vue` | 新增「我的待拨」区块，按钮调 `T7` 领取下一条并自动带入拨号面板（打通执行闭环） |
| `api/wh/task.js`（新增或扩展 `api/wh/index.js`） | 集中导出 T1–T14，页面内禁止拼 URL |

### 3.2 交互状态

- 任务 `PAUSED`：列表行置灰 + 显示暂停原因 tooltip；「继续」需二次确认（"恢复后将立即派单"）。
- `T7` 领取失败（4705）：toast 提示 + 自动刷新进度卡，不弹错误弹窗。
- 分配预览与落库结果不一致时（并发导致可用名单减少），提示「实际分配 X 条，剩余 Y 条未分配」。
- 进度卡数字变化用 `transition` 平滑，避免轮询造成闪动。

---

## 4. 兼容、灰度与回滚

| 项 | 策略 |
|---|---|
| 存量任务 | `assign_mode` 默认 `MANUAL`、`retry_max=0` → **行为与现在完全一致**（不自动重试、不自动分配） |
| 存量名单 | `assign_user_id` 为空 → `T7` 会把「未分配」名单视为公共池；若不想改变现状，上线后先执行一次性回填：`assign_user_id = task.owner_user_id` |
| 新状态 `PAUSED` | 旧前端遇到 `PAUSED` 未识别时按「未知状态」展示；后端在 `page` 出参同时返回 `statusText`，避免前端硬编码 |
| 唯一键 `uk_task_phone` | 建索引前先跑清洗脚本（同任务同号码保留最早一条，其余逻辑删除），脚本先 dry-run 输出冲突数 |
| 功能开关 | `task.loop.enabled`（`wh_config`，默认 true）；关闭后 `T1/T2/T5/T7/T9` 返回 `4706 功能未开启`，前端隐藏入口 |
| 回滚 | 代码回滚即可（均为加列 + 新接口）；`wh_task_dispatch_log`/`wh_task_progress_snapshot` 为独立新表，旧代码不感知；`uk_task_phone` 若在线上引发插入失败，可先 `DROP INDEX` 回退（保留数据） |

---

## 5. 验收要点

| # | 场景 | 预期 |
|---|---|---|
| A1 | 任务 `PENDING` 暂停 | 状态变 `PAUSED`，`T7` 领取返回 4705，进度卡显示「已暂停」 |
| A2 | 暂停后继续 | 状态回 `PENDING`，`next_dispatch_time=now`，可立即领取 |
| A3 | 对 `CLOSED` 任务暂停 | 返回 4702，不产生状态变更 |
| A4 | `LOAD_BALANCE` 分配 200 条给 3 人 | 3 人分得 67/67/66（或按当前负载倾斜），合计 200，`unassignedRemain` 正确 |
| A5 | 10 个坐席并发 `T7` 领同一任务 | 无重复 `customerId`；每人拿到不同名单；总领取数 = 可拨数 |
| A6 | 坐席领取后掉线（不回调） | 2 分钟后锁自动释放，名单可被他人领取 |
| A7 | `retry_max=2`，名单首次未接 | 首次 `UNREACHED`，`next_retry_time = +30min`；扫描后被重置为 `PENDING`；第 3 次失败后终态不再重试 |
| A8 | 手动重试 `scope=IDS` | 立即进入 `PENDING`（`next_retry_time=now`），不受间隔限制 |
| A9 | 进度统计与明细一致性 | `T12` 的 `total = pending + dialing + connected + unreached`；与数据库 `GROUP BY` 结果一致 |
| A10 | 通话记录回挂任务 | 从任务名单发起的通话，`wh_call_record.task_id` 有值，记录页「所属任务」列正确（补齐 G1） |
| A11 | 性能 | 单任务 5 万名单，`T12` P95 < 300ms；`T7` P95 < 150ms（走 `idx_customer_pick`） |
| A12 | 越权 | 非归属坐席且非主管调用 `T1/T5` 返回 4703；跨租户 `taskId` 返回 4701（不泄露存在性） |
