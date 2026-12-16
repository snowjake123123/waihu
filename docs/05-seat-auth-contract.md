# 坐席授权 接口契约设计（坐席号 · 技能组 · 并发 · 在线状态）

> 适用版本：`waihu` main（基线 `dab9dff`），后端 `jiuhuo-wh-platform`、前端 `jiuhuo-wh-platform-web`。
> 性质：功能阶段的**契约级设计**（表结构 + 接口 + 权限码 + 前端改动 + 验收要点），不含实现代码。
> 关联：`04-task-loop-contract.md`（自动分配依赖坐席负载与在线状态）、`03-line-design.md`（坐席可用线路）。

---

## 0. 现状与缺口（代码实证）

| 项 | 现状 | 证据 |
|---|---|---|
| 「坐席」概念 | **不存在独立实体**。「坐席」= `wh_phone_auth` 一行（员工 + 外显号码授权） | `db/02_schema.sql` `wh_phone_auth`；`entity/WhPhoneAuth` |
| 电话授权字段 | `user_id / user_name / dept_id / dept_name / org_id / org_name / app_id / app_name / display_phone / auth_status / month_call_count / month_fee` | 同上；`app_id` 由 `db/08_seat_app_and_arrears.sql` 补 |
| 坐席唯一性 | `uk_user_id(user_id, delete_flag, tenant_id)`：**一个员工只能有一条授权** | `wh_phone_auth` DDL |
| 坐席号 | **无**。只有 `wh_platform_app.staff_id`（线路商侧的坐席账号，不是业务坐席号） | `wh_platform_app` DDL |
| 技能组 | **无结构化字段**。仅作为配置键 `platform.ali.skillGroupId` 在拨号时透传 | `platform/WhPlatformResolver.java:253`、`platform/AliCccCallPlatform.java:81-83` |
| 并发 | **无**。只有 `wh_platform_app.seat_quota / seat_used`（坐席数量配额），不是单坐席并发路数 | `wh_platform_app` DDL |
| 在线状态 | **完全缺失**。无表、无接口、无心跳 | 全仓 grep `online/state/heartbeat` 无业务命中 |
| 现有接口 | `/wh/auth/{current, statistics, statistics/byUser, statistics/byDept, quota, app-quotas, page, save, toggleStatus, delete}` | `controller/WhPhoneAuthController.java:103-310` |

**结论**：现状把「外显号码授权」当成了「坐席」，导致坐席号、技能组、并发、在线状态四项能力无处落地。本期核心动作是**拆概念**：`电话授权（能否用外显号拨号）` 与 `坐席（可派单的服务单元）` 解耦，再叠技能组、并发与实时状态。

---

## 1. 数据模型

### 1.1 新表 `wh_seat`（坐席档案）

```sql
CREATE TABLE `wh_seat` (
  `id` bigint NOT NULL COMMENT '主键',
  `seat_no` varchar(32) NOT NULL COMMENT '坐席号（业务唯一，如 A001）',
  `seat_name` varchar(64) NOT NULL COMMENT '坐席名称/工号姓名',
  `user_id` bigint NOT NULL COMMENT '关联员工（ERP sys_user.id）',
  `user_name` varchar(50) NOT NULL COMMENT '员工姓名快照',
  `dept_id` bigint DEFAULT NULL COMMENT '部门id',
  `dept_name` varchar(100) DEFAULT NULL COMMENT '部门名称快照',
  `org_id` bigint NOT NULL DEFAULT '0' COMMENT '组织id，0=租户级',
  `org_name` varchar(128) DEFAULT '' COMMENT '组织名称快照',
  `app_id` bigint DEFAULT NULL COMMENT '所属应用 wh_platform_app.id',
  `phone_auth_id` bigint DEFAULT NULL COMMENT '对应电话授权 wh_phone_auth.id，可空（无外显权限也可建坐席）',
  `extension` varchar(32) DEFAULT NULL COMMENT '分机号/软电话分机',
  `staff_id` varchar(128) DEFAULT NULL COMMENT '线路商侧座席账号（原 app.staff_id 下沉）',
  `max_concurrent` int NOT NULL DEFAULT '1' COMMENT '单坐席最大并发通话数，默认1',
  `daily_call_limit` int NOT NULL DEFAULT '0' COMMENT '日呼叫上限，0=不限',
  `skill_group_id` bigint DEFAULT NULL COMMENT '主技能组（快照，多技能见 wh_seat_skill_rel）',
  `seat_type` varchar(16) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL普通/SUPERVISOR班长',
  `status` varchar(16) NOT NULL DEFAULT 'ENABLED' COMMENT 'ENABLED启用/DISABLED停用',
  `work_status` varchar(16) NOT NULL DEFAULT 'OFFLINE' COMMENT '冗余最新在线态（见 wh_seat_state）',
  `remark` varchar(255) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_seat_no` (`tenant_id`,`seat_no`,`delete_flag`),
  UNIQUE KEY `uk_seat_user` (`tenant_id`,`user_id`,`delete_flag`),
  KEY `idx_seat_org_status` (`tenant_id`,`org_id`,`status`),
  KEY `idx_seat_skill` (`skill_group_id`),
  KEY `idx_seat_app` (`app_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼坐席档案';
```

> `uk_seat_user` 保证「一员工一坐席」；`uk_seat_no` 保证租户内坐席号唯一（跨租户可重复）。`work_status` 是冗余列，仅为列表页减少 join，**权威值在 `wh_seat_state`**。

### 1.2 新表 `wh_seat_skill`（技能组）

```sql
CREATE TABLE `wh_seat_skill` (
  `id` bigint NOT NULL COMMENT '主键',
  `group_code` varchar(32) NOT NULL COMMENT '技能组编码，如 VIP/COMPLAINT',
  `group_name` varchar(64) NOT NULL COMMENT '技能组名称',
  `provider_skill_id` varchar(64) DEFAULT NULL COMMENT '线路商侧技能组ID（阿里 SkillGroupId / 腾讯 SkillGroupId）',
  `strategy` varchar(24) NOT NULL DEFAULT 'LONGEST_IDLE' COMMENT '分配策略：LONGEST_IDLE最长空闲/ROUND_ROBIN/LEAST_CALLS',
  `priority` int NOT NULL DEFAULT '100' COMMENT '数值小者优先',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `remark` varchar(255) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  `org_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_skill_code` (`tenant_id`,`group_code`,`delete_flag`),
  KEY `idx_skill_tenant` (`tenant_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='坐席技能组';
```

### 1.3 新表 `wh_seat_skill_rel`（坐席-技能组多对多）

```sql
CREATE TABLE `wh_seat_skill_rel` (
  `id` bigint NOT NULL COMMENT '主键',
  `seat_id` bigint NOT NULL,
  `skill_group_id` bigint NOT NULL,
  `level` int NOT NULL DEFAULT '1' COMMENT '技能等级，1-5，高者优先匹配',
  `is_primary` tinyint NOT NULL DEFAULT '0' COMMENT '是否主技能组',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_seat_skill` (`seat_id`,`skill_group_id`,`delete_flag`),
  KEY `idx_rel_skill` (`skill_group_id`,`level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='坐席与技能组关系';
```

### 1.4 新表 `wh_seat_state`（实时状态，1:1）

```sql
CREATE TABLE `wh_seat_state` (
  `id` bigint NOT NULL COMMENT '主键',
  `seat_id` bigint NOT NULL,
  `state` varchar(16) NOT NULL DEFAULT 'OFFLINE' COMMENT 'OFFLINE离线/IDLE空闲/RINGING振铃/TALKING通话中/ACW话后处理/BREAK小休',
  `state_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '进入当前状态时间',
  `state_duration` int NOT NULL DEFAULT '0' COMMENT '当前状态已持续秒数（心跳时刷新）',
  `current_call_id` bigint DEFAULT NULL COMMENT '当前通话 wh_call_record.id',
  `current_task_id` bigint DEFAULT NULL COMMENT '当前任务',
  `concurrency_used` int NOT NULL DEFAULT '0' COMMENT '当前并发占用（通话中，含呼入）',
  `break_reason` varchar(64) DEFAULT NULL COMMENT '小休原因：用餐/培训/其他',
  `heartbeat_time` datetime DEFAULT NULL COMMENT '最近心跳时间',
  `agent_ip` varchar(64) DEFAULT NULL COMMENT '坐席端IP（审计用）',
  `agent_version` varchar(32) DEFAULT NULL COMMENT '软电话/浏览器版本',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_state_seat` (`seat_id`),
  KEY `idx_state_state` (`tenant_id`,`state`,`state_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='坐席实时状态';
```

### 1.5 新表 `wh_seat_state_log`（状态流水，用于工时与报表）

```sql
CREATE TABLE `wh_seat_state_log` (
  `id` bigint NOT NULL COMMENT '主键',
  `seat_id` bigint NOT NULL,
  `from_state` varchar(16) DEFAULT NULL,
  `to_state` varchar(16) NOT NULL,
  `duration_sec` int NOT NULL DEFAULT '0' COMMENT '上一状态持续秒数',
  `reason` varchar(128) DEFAULT NULL COMMENT '切换原因/小休原因',
  `source` varchar(16) NOT NULL DEFAULT 'SEAT' COMMENT 'SEAT坐席操作/SYSTEM超时/SUPERVISOR强切',
  `operator_id` bigint DEFAULT NULL,
  `change_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_log_seat_time` (`tenant_id`,`seat_id`,`change_time`),
  KEY `idx_log_state_time` (`to_state`,`change_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='坐席状态变更流水';
```

### 1.6 存量表变更

```sql
-- 电话授权与坐席解耦：外显授权保留原语义，只增加指向坐席的引用
ALTER TABLE `wh_phone_auth`
  ADD COLUMN `seat_id` bigint DEFAULT NULL COMMENT '关联坐席id，可空' AFTER `app_name`,
  ADD KEY `idx_auth_seat` (`seat_id`);

-- 应用侧坐席配额口径补充（seat_used 由坐席表实时汇总，不再单独维护漂移）
ALTER TABLE `wh_platform_app`
  ADD COLUMN `seat_no_prefix` varchar(16) DEFAULT NULL COMMENT '坐席号自动生成前缀，如 A',
  ADD COLUMN `auto_generate_seat` tinyint NOT NULL DEFAULT '0' COMMENT '1=授权时自动建坐席';
```

> **不新建 `wh_seat` 与 `wh_phone_auth` 的强外键**：两者是 0..1 关系（可先建坐席后授权），由服务层维护一致性。

---

## 2. 接口契约

> 风格同现有：`POST + JSON`、分页 `pageNum/pageSize`、返回 `{total,list}`、ID 出参字符串、`BaseResult` 业务码。三端路径前缀不同但复用同一套 Service：
> - 企业端 `/wh/tenant/seat/**`（租户内自助，`WhTenantAdminInterceptor` 校验）
> - 平台端 `/wh/platform/seat/**`（跨租户运营，`WhAdminGuard` 校验）
> - 坐席本人 `/wh/seat/self/**`（仅本人，租户插件自动隔离）

### 2.1 坐席档案

| # | 方法 | 路径（企业端） | 平台端 | 权限码 | 说明 |
|---|---|---|---|---|---|
| S1 | POST | `/wh/tenant/seat/page` | `/wh/platform/seat/page` | `menu.tenant.seat` / `menu.platform.seat` | 分页（部门/技能组/状态/在线态/关键字） |
| S2 | GET | `/wh/tenant/seat/{id}` | 同构 | `menu.tenant.seat` | 详情（含技能组、电话授权、当前状态） |
| S3 | POST | `/wh/tenant/seat/save` | — | `btn.tenant.seat.add` | 新增 |
| S4 | POST | `/wh/tenant/seat/update` | — | `btn.tenant.seat.edit` | 修改（坐席号不可改，需走改号接口） |
| S5 | POST | `/wh/tenant/seat/status` | — | `btn.tenant.seat.edit` | 启用/停用（停用前强制下线） |
| S6 | POST | `/wh/tenant/seat/delete` | — | `btn.tenant.seat.del` | 逻辑删除（有进行中通话时拒绝） |
| S7 | POST | `/wh/tenant/seat/changeNo` | — | `btn.tenant.seat.edit` | 改坐席号（校验唯一 + 写审计） |

**S1 出参**

```json
{ "total": 24, "list": [{
  "id": "2123...301", "seatNo": "A001", "seatName": "张三", "userId": "1900...021",
  "deptId": "1900...010", "deptName": "销售一部", "orgId": "0",
  "appId": "2123...101", "appName": "上海应用",
  "extension": "8001", "staffId": "agent_001",
  "maxConcurrent": 2, "concurrencyUsed": 1,
  "skillGroups": [ { "skillGroupId": "2123...201", "groupName": "VIP", "level": 5, "isPrimary": 1 } ],
  "status": "ENABLED", "workStatus": "TALKING", "currentCallId": "2123...900",
  "displayPhone": "13800001111", "authStatus": 1,
  "todayCalls": 42, "todayConnected": 26, "todayTalkSec": 3720, "todayCost": 44.64
}] }
```

**S3/S4 入参**

```json
{ "seatNo": "A001", "seatName": "张三", "userId": "1900...021",
  "deptId": "1900...010", "orgId": "0", "appId": "2123...101",
  "extension": "8001", "staffId": "agent_001",
  "maxConcurrent": 2, "dailyCallLimit": 200,
  "skillGroupIds": [ { "skillGroupId": "2123...201", "level": 5, "isPrimary": 1 } ],
  "seatType": "NORMAL", "phoneAuthId": "2123...401", "remark": "" }
```

校验规则：
1. `seatNo` 租户内唯一且符合 `^[A-Za-z0-9_-]{2,32}$`；`userId` 在租户内唯一。
2. `maxConcurrent ∈ [1,10]`；超过 `app.seat_quota` 剩余额度时拒绝（`4801 坐席配额不足`）。
3. `skillGroupIds` 必须属于同租户；`isPrimary` 最多 1 个。
4. `phoneAuthId` 为空允许（无外显权限的坐席不能拨号，但可做班长监听）。
5. 坐席号不允许直接 `update` 修改（防历史通话断链），必须走 S7 并写 `wh_operation_audit`。

### 2.2 技能组

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| K1 | POST | `/wh/tenant/seat/skill/page` | `menu.tenant.seat` | 技能组列表 |
| K2 | POST | `/wh/tenant/seat/skill/save` | `btn.tenant.seat.skill` | 新增/修改（含 `providerSkillId`） |
| K3 | POST | `/wh/tenant/seat/skill/delete` | `btn.tenant.seat.skill` | 删除（有坐席关联时拒绝，返回关联清单） |
| K4 | POST | `/wh/tenant/seat/skill/bind` | `btn.tenant.seat.skill` | 批量设置坐席技能组（覆盖式） |

`K4` 入参：`{ "seatIds": ["..."], "skillGroups": [ { "skillGroupId": "...", "level": 5, "isPrimary": 1 } ] }`；出参 `{ "updated": 12 }`。

> `providerSkillId` 用于替换现在硬编码的 `platform.ali.skillGroupId` 配置（`WhPlatformResolver.java:253`）：拨号时按坐席主技能组取值，**保留 config 作为兜底**，避免存量租户配置失效。

### 2.3 在线状态

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| Z1 | POST | `/wh/seat/self/state` | — | 坐席本人切换状态（上线/小休/下线） |
| Z2 | POST | `/wh/seat/self/heartbeat` | — | 心跳（默认 30s），返回服务端当前状态与待拨提示 |
| Z3 | GET | `/wh/seat/self/state` | — | 查询本人状态（含当日工时统计） |
| Z4 | POST | `/wh/tenant/seat/state/page` | `menu.tenant.seat` | 状态看板（在线/空闲/通话/小休，按组织） |
| Z5 | POST | `/wh/tenant/seat/state/force` | `btn.tenant.seat.force` | 班长强制下线/强制小休 |
| Z6 | GET | `/wh/tenant/seat/statistics` | `menu.tenant.seat` | 实时汇总（各状态人数、平均通话时长、当前并发） |
| Z7 | POST | `/wh/tenant/seat/worktime` | `menu.tenant.seat` | 工时报表（按天/人，读 `wh_seat_state_log`） |

**Z1 入参/出参**

```json
// 请求
{ "state": "BREAK", "breakReason": "用餐" }
// 响应
{ "data": { "seatId": "2123...301", "state": "BREAK", "stateTime": "2026-12-16 12:01:00",
            "allowedNext": ["IDLE","OFFLINE"] } }
```

**Z2 出参（心跳兼作「拉取指令」通道）**

```json
{ "data": { "state": "IDLE", "serverTime": "2026-12-16 12:00:30",
            "pendingCalls": 3, "hasNewTask": true,
            "notice": "线路 SH-TEL-01 已恢复" } }
```

**状态机（服务端强校验，非法流转返回 4802）**

```
OFFLINE --上线--> IDLE
IDLE    --派单/呼入--> RINGING --接听--> TALKING --挂断--> ACW --超时/提交--> IDLE
IDLE/TALKING? --> BREAK（通话中禁止小休 → 4803）
任意    --下线--> OFFLINE（通话中禁止下线 → 4803，需先挂断）
RINGING --超时未接--> IDLE（写 log，source=SYSTEM）
TALKING --超过 4h 未挂断--> 系统告警，不强制改态
心跳超时：heartbeat_time 超过 90s（3 个心跳周期）→ SYSTEM 置 OFFLINE，写 log
```

- 状态切换**只允许坐席本人或班长强制**（Z5 需 `source=SUPERVISOR` + 原因）。
- `OFFLINE` 时 `Z2` 心跳不恢复上线，必须显式 `Z1 state=IDLE`（防止误上线接到派单）。
- 心跳接口**必须轻量**：只更新 `heartbeat_time` + 返回状态，不做聚合查询（否则 100 坐席 × 30s 会打出 QPS 峰值）。待拨数由前端单独调 `04` 的 `T12`。

### 2.4 与任务派单、线路的衔接

| 衔接点 | 规则 |
|---|---|
| 自动分配（`04` T5 `LOAD_BALANCE`） | 只把名单分给 `status=ENABLED` 且 `work_status ∈ {IDLE, TALKING}` 的坐席；`OFFLINE/BREAK` 不参与；`SKILL` 策略读 `wh_seat_skill_rel` |
| 坐席领取（`04` T7） | 校验 `concurrency_used < max_concurrent`，否则返回 `4705` 并提示「已达并发上限」 |
| 并发计数 | `TALKING` 时 `concurrency_used = 进行中通话数`；挂断后回落；`max_concurrent>1` 才允许并发接听 |
| 外显号码 | 仍取 `wh_phone_auth.display_phone`（现状不变）；坐席无授权 → 拒绝拨号并提示先完成电话授权 |
| 技能组透传 | 拨号时优先用坐席主技能组 `provider_skill_id`，缺失回退 `platform.ali.skillGroupId` 配置 |
| 线路 | 坐席可用线路由 `03` 的 `wh_line_bind(SEAT)` 决定；`OFFLINE` 不影响线路，但不可派单 |

### 2.5 权限码汇总

| 权限码 | 端 | 说明 |
|---|---|---|
| `menu.tenant.seat` | 企业端 | 坐席管理菜单 |
| `btn.tenant.seat.add` / `.edit` / `.del` | 企业端 | 档案维护 |
| `btn.tenant.seat.skill` | 企业端 | 技能组维护与分配 |
| `btn.tenant.seat.force` | 企业端 | 强制下线/小休 |
| `menu.platform.seat` | 平台端 | 跨租户坐席视图（只读 + 配额调整） |

> 坐席本人接口（`/wh/seat/self/**`）**不需要权限码**，仅校验登录态与本人身份；但需在网关层做频率限制（心跳 30s/次，超频返回 429）。

---

## 3. 前端改动

### 3.1 企业端：坐席管理

| 位置 | 改动 |
|---|---|
| 新增 `views/tenant/seat/index.vue`（或并入 `tenant/auth` 加 Tab「坐席」） | 列表：坐席号、姓名、部门、技能组、并发（已用/上限）、状态灯、当前通话、今日通话/接通、操作 |
| `components/SeatEditDrawer.vue` | 档案编辑：坐席号、关联员工、部门、应用、分机、`max_concurrent`、日上限、技能组多选（含等级/主技能组） |
| `components/SeatSkillDrawer.vue` | 技能组 CRUD + 批量分配 |
| `components/SeatStateBoard.vue` | 状态看板：按状态分列（空闲/振铃/通话/小休/离线），支持强制下线 |
| `views/tenant/auth/index.vue` | 电话授权列表加「坐席号」「在线状态」两列，新增「一键建坐席」按钮（按 `user_id` 生成 `seat_no`） |

### 3.2 工作台：本人状态

| 位置 | 改动 |
|---|---|
| `layout/index.vue` 顶栏右侧 | 状态切换器（空闲/小休/下线）+ 状态点 + 当前通话计时；`BREAK` 需选原因 |
| `views/workbench/home/index.vue` | 上线后才允许拨号；`OFFLINE` 时拨号按钮置灰并提示「请先上线」；顶部显示并发占用 `1/2` |
| `utils/seat.js`（新增） | 心跳单例：登录后启动 `setInterval` 30s 调 `Z2`，页面隐藏时降频到 60s，`beforeunload` 调 `Z1` 下线（尽力而为） |
| `api/wh/seat.js`（新增） | 集中导出 S/K/Z 系列接口 |

### 3.3 平台端

| 位置 | 改动 |
|---|---|
| `views/admin/app/index.vue` | 「坐席配额」列旁加「明细」抽屉（调 `/wh/platform/seat/page?appId=`），显示 `seat_used` 实时值 |
| `views/admin/overview/index.vue` | 概览加「在线坐席数 / 通话中」两块指标 |

---

## 4. 兼容、灰度与回滚

| 项 | 策略 |
|---|---|
| 存量「坐席」= 电话授权 | 提供一次性脚本：为每条 `wh_phone_auth`（`auth_status=1`）生成 `wh_seat`（`seat_no` 取 `user_id` 后 6 位或按 `app.seat_no_prefix` 生成，`max_concurrent=1`），`wh_phone_auth.seat_id` 回填；脚本幂等、先 dry-run |
| 存量拨号 | 不依赖坐席也能拨号（现状路径保留）：`/wh/call/start` 仅在「坐席存在且 `OFFLINE`」时拦截，无坐席按旧行为放行；开关 `seat.enforce.online`（默认 false）控制是否强制上线 |
| 技能组配置 | `platform.ali.skillGroupId` 保留为兜底，`wh_seat_skill.provider_skill_id` 优先；无坐席技能组时行为与现在一致 |
| 并发 | 默认 `max_concurrent=1`，与现状（无并发控制）差异仅体现在「已有通话时禁止再拨」，属于期望行为 |
| 心跳压力 | 前端 30s 心跳 + 后端仅更新一行；若坐席数 > 500，改为批量上报接口（预留 `/wh/seat/self/heartbeat/batch`） |
| 回滚 | 全部为新增表 + 可空列；回滚旧镜像即回到「无坐席概念」，`wh_seat*` 数据保留不影响旧逻辑；`seat.enforce.online=false` 可即时关闭拦截 |

---

## 5. 验收要点

| # | 场景 | 预期 |
|---|---|---|
| B1 | 新增坐席（坐席号重复） | 返回 `4801` 明确提示「坐席号已存在」 |
| B2 | 同一员工建两个坐席 | 拒绝（`uk_seat_user`），提示「该员工已有坐席 A001」 |
| B3 | 坐席数超过应用配额 | 返回 `4801 坐席配额不足（已用 10/10）」 |
| B4 | 坐席上线 → 派单 → 接听 → 挂断 → ACW → 空闲 | 状态依次流转，`wh_seat_state_log` 有 5 条记录，时长正确 |
| B5 | 通话中点「小休」 | 返回 `4803`，状态不变 |
| B6 | 坐席关闭浏览器不操作 | 90s 内心跳超时，SYSTEM 置 `OFFLINE` 并写 log（`source=SYSTEM`） |
| B7 | 班长强制下线通话中坐席 | 需填原因，状态变更 + 审计，前端该坐席收到 401/403 提示 |
| B8 | `max_concurrent=1` 的坐席已有通话再领单 | 返回 `4705`，不产生重复派单 |
| B9 | `SKILL` 策略分配 | 只分给拥有对应技能组的坐席，`level` 高者优先 |
| B10 | 技能组 `provider_skill_id` 配置后拨号 | 请求线路商时带上该技能组，未配置时回退 config 值 |
| B11 | 电话授权与坐席解耦 | 有坐席无授权 → 可登录工作台但拨号被拒并提示；有授权无坐席 → 按开关决定是否可拨 |
| B12 | 工时报表 | `wh_seat_state_log` 汇总的「空闲/通话/小休」时长之和 = 在线总时长（±1 个心跳周期误差） |
| B13 | 越权 | 普通坐席调 `Z5` 返回 403；跨租户 `seatId` 返回 404 语义（不泄露存在性） |
| B14 | 性能 | 状态看板 200 坐席 P95 < 400ms；心跳接口 P95 < 50ms |
