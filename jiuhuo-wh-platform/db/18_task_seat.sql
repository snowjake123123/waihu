-- =============================================================================
-- 2026-12-16 功能二期：任务执行闭环 + 坐席授权
-- 1) 任务闭环：PAUSED 状态、自动分配、原子领取、重试、进度快照
-- 2) 坐席授权：坐席档案、技能组、实时状态、状态流水
-- 3) 存量兼容：为启用中的电话授权幂等补建坐席，回填任务名单归属与进度计数
--
-- 可重复执行：建表 CREATE TABLE IF NOT EXISTS；加列/加索引先查 information_schema
-- 再以 PREPARE 动态执行；配置 INSERT IGNORE；回填均带 NOT EXISTS / 条件更新。
--
-- 执行：mysql -h<host> -P<port> -u<user> -p <db> < db/18_task_seat.sql
-- 说明：本脚本不新增 wh_call_task_customer 唯一键（存量重复号码无法安全兜底），
-- 改为普通索引 idx_customer_task_phone，去重仍由导入策略控制。
-- =============================================================================

-- ------------------------------------------------------------------
-- 1. wh_call_task：分配模式、重试策略、暂停与进度冗余列
-- ------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'assign_mode');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `assign_mode` varchar(16) NOT NULL DEFAULT ''MANUAL'' COMMENT ''分配模式：MANUAL手工/AUTO自动/CLAIM抢单'' AFTER `status`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'assign_strategy');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `assign_strategy` varchar(24) DEFAULT NULL COMMENT ''自动分配策略：ROUND_ROBIN轮询/LOAD_BALANCE按负载/SKILL技能组匹配'' AFTER `assign_mode`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'skill_group_id');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `skill_group_id` bigint DEFAULT NULL COMMENT ''SKILL 策略使用的技能组；空=按名单来源匹配'' AFTER `assign_strategy`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'retry_max');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `retry_max` int NOT NULL DEFAULT ''0'' COMMENT ''单条名单最大重试次数，0=不重试'' AFTER `skill_group_id`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'retry_interval_sec');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `retry_interval_sec` int NOT NULL DEFAULT ''1800'' COMMENT ''重试间隔秒，到点才可再次进入待拨'' AFTER `retry_max`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'retry_only_unreached');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `retry_only_unreached` tinyint NOT NULL DEFAULT ''1'' COMMENT ''仅对 UNREACHED 重试 1是 0包含全部失败'' AFTER `retry_interval_sec`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'paused_time');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `paused_time` datetime DEFAULT NULL COMMENT ''最近暂停时间'' AFTER `plan_time`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'pause_reason');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `pause_reason` varchar(255) DEFAULT NULL COMMENT ''暂停原因'' AFTER `paused_time`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'next_dispatch_time');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `next_dispatch_time` datetime DEFAULT NULL COMMENT ''下次可派单时间（限流/冷却）'' AFTER `pause_reason`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'pending_count');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `pending_count` int NOT NULL DEFAULT ''0'' COMMENT ''待拨数（不含待重试）'' AFTER `total_count`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'unreached_count');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `unreached_count` int NOT NULL DEFAULT ''0'' COMMENT ''未接通数'' AFTER `connected_count`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'retry_pending_count');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `retry_pending_count` int NOT NULL DEFAULT ''0'' COMMENT ''待重试数'' AFTER `unreached_count`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'version');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `version` int NOT NULL DEFAULT ''0'' COMMENT ''乐观锁版本''', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND INDEX_NAME = 'idx_task_status_dispatch');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD KEY `idx_task_status_dispatch` (`tenant_id`,`status`,`next_dispatch_time`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND INDEX_NAME = 'idx_task_owner_status');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD KEY `idx_task_owner_status` (`owner_user_id`,`status`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ------------------------------------------------------------------
-- 2. wh_call_task_customer：分配、重试、领取锁
-- ------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND COLUMN_NAME = 'assign_user_id');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD COLUMN `assign_user_id` bigint DEFAULT NULL COMMENT ''分配给的坐席id，空=未分配'' AFTER `dial_status`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND COLUMN_NAME = 'assign_user_name');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD COLUMN `assign_user_name` varchar(50) DEFAULT NULL COMMENT ''坐席姓名快照'' AFTER `assign_user_id`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND COLUMN_NAME = 'assign_time');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD COLUMN `assign_time` datetime DEFAULT NULL COMMENT ''分配时间'' AFTER `assign_user_name`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND COLUMN_NAME = 'attempt_count');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD COLUMN `attempt_count` int NOT NULL DEFAULT ''0'' COMMENT ''已尝试次数（含首次）'' AFTER `assign_time`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND COLUMN_NAME = 'last_attempt_time');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD COLUMN `last_attempt_time` datetime DEFAULT NULL COMMENT ''最近一次拨打时间'' AFTER `attempt_count`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND COLUMN_NAME = 'next_retry_time');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD COLUMN `next_retry_time` datetime DEFAULT NULL COMMENT ''下次可重试时间，空=不重试'' AFTER `last_attempt_time`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND COLUMN_NAME = 'fail_code');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD COLUMN `fail_code` varchar(32) DEFAULT NULL COMMENT ''失败码：NO_ANSWER/BUSY/INVALID/REJECT/LINE_ERROR'' AFTER `fail_reason`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND COLUMN_NAME = 'lock_by');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD COLUMN `lock_by` bigint DEFAULT NULL COMMENT ''领取锁持有坐席，防并发重复派单'' AFTER `fail_code`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND COLUMN_NAME = 'lock_time');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD COLUMN `lock_time` datetime DEFAULT NULL COMMENT ''加锁时间，超时自动释放'' AFTER `lock_by`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND INDEX_NAME = 'idx_customer_pick');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD KEY `idx_customer_pick` (`tenant_id`,`task_id`,`dial_status`,`next_retry_time`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND INDEX_NAME = 'idx_customer_assign');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD KEY `idx_customer_assign` (`assign_user_id`,`dial_status`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND INDEX_NAME = 'idx_customer_lock');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD KEY `idx_customer_lock` (`lock_by`,`lock_time`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task_customer' AND INDEX_NAME = 'idx_customer_task_phone');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task_customer` ADD KEY `idx_customer_task_phone` (`task_id`,`phone`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ------------------------------------------------------------------
-- 3. wh_task_dispatch_log：分配/领取/重试/状态流转审计
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_task_dispatch_log` (
  `id` bigint NOT NULL COMMENT '主键',
  `task_id` bigint NOT NULL COMMENT '任务id',
  `customer_id` bigint DEFAULT NULL COMMENT '名单id，状态流转时为空',
  `action` varchar(24) NOT NULL COMMENT 'ASSIGN分配/PICK领取/RETRY重试/PAUSE暂停/RESUME继续/CLOSE关闭',
  `from_status` varchar(20) DEFAULT NULL COMMENT '变更前状态',
  `to_status` varchar(20) DEFAULT NULL COMMENT '变更后状态',
  `user_id` bigint DEFAULT NULL COMMENT '涉及的坐席',
  `user_name` varchar(50) DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL COMMENT '原因/备注',
  `source` varchar(16) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/AUTO/SYSTEM',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_log_task_time` (`tenant_id`,`task_id`,`create_time`),
  KEY `idx_log_user_time` (`user_id`,`create_time`),
  KEY `idx_log_action` (`action`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼任务分配与状态流转日志';

-- ------------------------------------------------------------------
-- 4. wh_task_progress_snapshot：进度趋势
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_task_progress_snapshot` (
  `id` bigint NOT NULL COMMENT '主键',
  `task_id` bigint NOT NULL,
  `snap_time` datetime NOT NULL COMMENT '快照时间（整十分钟）',
  `total_count` int NOT NULL DEFAULT '0',
  `pending_count` int NOT NULL DEFAULT '0',
  `called_count` int NOT NULL DEFAULT '0',
  `connected_count` int NOT NULL DEFAULT '0',
  `unreached_count` int NOT NULL DEFAULT '0',
  `retry_pending_count` int NOT NULL DEFAULT '0',
  `connect_rate` decimal(5,2) NOT NULL DEFAULT '0.00' COMMENT '接通率%',
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_snap` (`task_id`,`snap_time`,`delete_flag`),
  KEY `idx_snap_tenant_time` (`tenant_id`,`snap_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务进度快照';

-- ------------------------------------------------------------------
-- 5. wh_call_record：通话回挂任务
-- ------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND COLUMN_NAME = 'task_id');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_record` ADD COLUMN `task_id` bigint DEFAULT NULL COMMENT ''来源外呼任务id'' AFTER `target_id`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND COLUMN_NAME = 'task_name');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_record` ADD COLUMN `task_name` varchar(100) DEFAULT NULL COMMENT ''任务名称快照'' AFTER `task_id`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND INDEX_NAME = 'idx_record_task');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_record` ADD KEY `idx_record_task` (`tenant_id`,`task_id`,`call_time`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ------------------------------------------------------------------
-- 6. wh_seat：坐席档案（与电话授权解耦）
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_seat` (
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
  `phone_auth_id` bigint DEFAULT NULL COMMENT '对应电话授权 wh_phone_auth.id，可空',
  `extension` varchar(32) DEFAULT NULL COMMENT '分机号/软电话分机',
  `staff_id` varchar(128) DEFAULT NULL COMMENT '线路商侧座席账号',
  `max_concurrent` int NOT NULL DEFAULT '1' COMMENT '单坐席最大并发通话数，默认1',
  `daily_call_limit` int NOT NULL DEFAULT '0' COMMENT '日呼叫上限，0=不限',
  `skill_group_id` bigint DEFAULT NULL COMMENT '主技能组快照',
  `seat_type` varchar(16) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL普通/SUPERVISOR班长',
  `status` varchar(16) NOT NULL DEFAULT 'ENABLED' COMMENT 'ENABLED启用/DISABLED停用',
  `work_status` varchar(16) NOT NULL DEFAULT 'OFFLINE' COMMENT '冗余最新在线态，权威值在 wh_seat_state',
  `remark` varchar(255) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  `active_seat_no` varchar(64) GENERATED ALWAYS AS (CASE WHEN `delete_flag` = 0 THEN CONCAT(`tenant_id`, '#', `seat_no`) ELSE NULL END) STORED COMMENT '仅未删除行参与唯一约束',
  `active_seat_user` varchar(64) GENERATED ALWAYS AS (CASE WHEN `delete_flag` = 0 THEN CONCAT(`tenant_id`, '#', `user_id`) ELSE NULL END) STORED COMMENT '仅未删除行参与唯一约束',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_seat_no_active` (`active_seat_no`),
  UNIQUE KEY `uk_seat_user_active` (`active_seat_user`),
  KEY `idx_seat_org_status` (`tenant_id`,`org_id`,`status`),
  KEY `idx_seat_skill` (`skill_group_id`),
  KEY `idx_seat_app` (`app_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼坐席档案';

-- ------------------------------------------------------------------
-- 7. wh_seat_skill：技能组
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_seat_skill` (
  `id` bigint NOT NULL COMMENT '主键',
  `group_code` varchar(32) NOT NULL COMMENT '技能组编码，如 VIP/COMPLAINT',
  `group_name` varchar(64) NOT NULL COMMENT '技能组名称',
  `provider_skill_id` varchar(64) DEFAULT NULL COMMENT '线路商侧技能组ID',
  `strategy` varchar(24) NOT NULL DEFAULT 'LONGEST_IDLE' COMMENT '分配策略',
  `priority` int NOT NULL DEFAULT '100' COMMENT '数值小者优先',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `remark` varchar(255) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  `org_id` bigint NOT NULL DEFAULT '0',
  `active_group_code` varchar(80) GENERATED ALWAYS AS (CASE WHEN `delete_flag` = 0 THEN CONCAT(`tenant_id`, '#', `group_code`) ELSE NULL END) STORED COMMENT '仅未删除行参与唯一约束',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_skill_code_active` (`active_group_code`),
  KEY `idx_skill_tenant` (`tenant_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='坐席技能组';

-- ------------------------------------------------------------------
-- 8. wh_seat_skill_rel：坐席-技能组多对多
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_seat_skill_rel` (
  `id` bigint NOT NULL COMMENT '主键',
  `seat_id` bigint NOT NULL,
  `skill_group_id` bigint NOT NULL,
  `level` int NOT NULL DEFAULT '1' COMMENT '技能等级，1-5，高者优先匹配',
  `is_primary` tinyint NOT NULL DEFAULT '0' COMMENT '是否主技能组',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  `active_rel` varchar(64) GENERATED ALWAYS AS (CASE WHEN `delete_flag` = 0 THEN CONCAT(`seat_id`, '#', `skill_group_id`) ELSE NULL END) STORED COMMENT '仅未删除行参与唯一约束',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_seat_skill_active` (`active_rel`),
  KEY `idx_rel_skill` (`skill_group_id`,`level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='坐席与技能组关系';

-- ------------------------------------------------------------------
-- 9. wh_seat_state：实时状态（1:1）
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_seat_state` (
  `id` bigint NOT NULL COMMENT '主键',
  `seat_id` bigint NOT NULL,
  `state` varchar(16) NOT NULL DEFAULT 'OFFLINE' COMMENT 'OFFLINE/IDLE/RINGING/TALKING/ACW/BREAK',
  `state_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '进入当前状态时间',
  `state_duration` int NOT NULL DEFAULT '0' COMMENT '当前状态已持续秒数（心跳刷新）',
  `current_call_id` bigint DEFAULT NULL COMMENT '当前通话 wh_call_record.id',
  `current_task_id` bigint DEFAULT NULL COMMENT '当前任务',
  `concurrency_used` int NOT NULL DEFAULT '0' COMMENT '当前并发占用',
  `break_reason` varchar(64) DEFAULT NULL COMMENT '小休原因',
  `heartbeat_time` datetime DEFAULT NULL COMMENT '最近心跳时间',
  `agent_ip` varchar(64) DEFAULT NULL COMMENT '坐席端IP',
  `agent_version` varchar(32) DEFAULT NULL COMMENT '软电话/浏览器版本',
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_state_seat` (`seat_id`,`delete_flag`),
  KEY `idx_state_state` (`tenant_id`,`state`,`state_time`),
  KEY `idx_state_heartbeat` (`tenant_id`,`heartbeat_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='坐席实时状态';

-- ------------------------------------------------------------------
-- 10. wh_seat_state_log：状态流水（工时报表）
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_seat_state_log` (
  `id` bigint NOT NULL COMMENT '主键',
  `seat_id` bigint NOT NULL,
  `from_state` varchar(16) DEFAULT NULL,
  `to_state` varchar(16) NOT NULL,
  `duration_sec` int NOT NULL DEFAULT '0' COMMENT '上一状态持续秒数',
  `reason` varchar(128) DEFAULT NULL COMMENT '切换原因/小休原因',
  `source` varchar(16) NOT NULL DEFAULT 'SEAT' COMMENT 'SEAT坐席操作/SYSTEM超时/SUPERVISOR强切',
  `operator_id` bigint DEFAULT NULL,
  `change_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_log_seat_time` (`tenant_id`,`seat_id`,`change_time`),
  KEY `idx_log_state_time` (`to_state`,`change_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='坐席状态变更流水';

-- ------------------------------------------------------------------
-- 11. 存量表变更：电话授权挂坐席、应用坐席号规则
-- ------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_phone_auth' AND COLUMN_NAME = 'seat_id');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_phone_auth` ADD COLUMN `seat_id` bigint DEFAULT NULL COMMENT ''关联坐席id，可空'' AFTER `app_name`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_phone_auth' AND INDEX_NAME = 'idx_auth_seat');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_phone_auth` ADD KEY `idx_auth_seat` (`seat_id`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_platform_app' AND COLUMN_NAME = 'seat_no_prefix');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_platform_app` ADD COLUMN `seat_no_prefix` varchar(16) DEFAULT NULL COMMENT ''坐席号自动生成前缀，如 A''', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_platform_app' AND COLUMN_NAME = 'auto_generate_seat');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_platform_app` ADD COLUMN `auto_generate_seat` tinyint NOT NULL DEFAULT ''0'' COMMENT ''1=授权时自动建坐席''', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ------------------------------------------------------------------
-- 12. 存量兼容回填（幂等）
-- 12.1 为启用中的电话授权补建坐席：一员工一坐席，坐席号按应用前缀 + 租户内序号
-- ------------------------------------------------------------------
INSERT INTO `wh_seat`
  (`id`, `seat_no`, `seat_name`, `user_id`, `user_name`, `dept_id`, `dept_name`,
   `org_id`, `org_name`, `app_id`, `phone_auth_id`, `max_concurrent`, `daily_call_limit`,
   `seat_type`, `status`, `work_status`, `create_time`, `delete_flag`, `tenant_id`, `remark`)
SELECT a.id,
       CONCAT(COALESCE(NULLIF(app.seat_no_prefix, ''), 'S'),
              LPAD(COALESCE(mx.max_seq, 0)
                   + ROW_NUMBER() OVER (PARTITION BY a.tenant_id ORDER BY a.id), 4, '0')),
       a.user_name, a.user_id, a.user_name, a.dept_id, a.dept_name,
       COALESCE(a.org_id, 0), COALESCE(a.org_name, ''),
       a.app_id, a.id, 1, 0,
       'NORMAL', 'ENABLED', 'OFFLINE', NOW(), 0, a.tenant_id,
       '存量电话授权自动补建'
FROM `wh_phone_auth` a
LEFT JOIN `wh_platform_app` app ON app.id = a.app_id AND app.delete_flag = 0
LEFT JOIN (
  -- 按租户取现有坐席号的最大序号，新增授权续号，避免重复执行时撞唯一键
  SELECT tenant_id,
         MAX(CAST(REGEXP_SUBSTR(seat_no, '[0-9]+$') AS UNSIGNED)) AS max_seq
  FROM `wh_seat`
  WHERE delete_flag = 0
  GROUP BY tenant_id
) mx ON mx.tenant_id = a.tenant_id
WHERE a.auth_status = 1
  AND a.delete_flag = 0
  AND a.tenant_id > 0
  AND NOT EXISTS (
    SELECT 1 FROM `wh_seat` s
     WHERE s.tenant_id = a.tenant_id AND s.user_id = a.user_id AND s.delete_flag = 0
  );

-- 12.2 电话授权回填 seat_id
UPDATE `wh_phone_auth` a
JOIN `wh_seat` s
  ON s.user_id = a.user_id AND s.tenant_id = a.tenant_id AND s.delete_flag = 0
SET a.seat_id = s.id
WHERE a.seat_id IS NULL;

-- 12.3 坐席状态初始化
INSERT INTO `wh_seat_state` (`id`, `seat_id`, `state`, `state_time`, `concurrency_used`, `delete_flag`, `tenant_id`, `update_time`)
SELECT s.id + 5000000000000000000, s.id, 'OFFLINE', NOW(), 0, 0, s.tenant_id, NOW()
FROM `wh_seat` s
WHERE s.delete_flag = 0
  AND NOT EXISTS (SELECT 1 FROM `wh_seat_state` st WHERE st.seat_id = s.id AND st.delete_flag = 0);

-- 12.4 存量名单归属回填：保持「任务归属坐席」的原有行为，避免升级后所有人都能领存量名单
UPDATE `wh_call_task_customer` c
JOIN `wh_call_task` t ON t.id = c.task_id AND t.delete_flag = 0
SET c.assign_user_id = t.owner_user_id,
    c.assign_user_name = t.owner_user_name,
    c.assign_time = COALESCE(c.create_time, NOW())
WHERE c.assign_user_id IS NULL
  AND c.delete_flag = 0;

-- 12.5 存量任务进度计数回填（只补 0 值，不覆盖已运行数据）
UPDATE `wh_call_task` t
SET t.pending_count = (
      SELECT COUNT(*) FROM `wh_call_task_customer` c
       WHERE c.task_id = t.id AND c.delete_flag = 0 AND c.dial_status = 'PENDING'
    ),
    t.unreached_count = (
      SELECT COUNT(*) FROM `wh_call_task_customer` c
       WHERE c.task_id = t.id AND c.delete_flag = 0 AND c.dial_status = 'UNREACHED'
    ),
    t.retry_pending_count = 0
WHERE t.delete_flag = 0
  AND t.pending_count = 0
  AND t.unreached_count = 0;

-- ------------------------------------------------------------------
-- 13. 平台开关（默认值；INSERT IGNORE 不覆盖运营手工调整）
-- ------------------------------------------------------------------
INSERT IGNORE INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `updated_time`)
VALUES ('task.loop.enabled', 'true', 0, NOW());

INSERT IGNORE INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `updated_time`)
VALUES ('task.pick.lock.sec', '120', 0, NOW());

INSERT IGNORE INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `updated_time`)
VALUES ('task.dialing.timeout.sec', '600', 0, NOW());

INSERT IGNORE INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `updated_time`)
VALUES ('seat.enforce.online', 'false', 0, NOW());

INSERT IGNORE INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `updated_time`)
VALUES ('seat.heartbeat.timeout.sec', '90', 0, NOW());

INSERT IGNORE INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `updated_time`)
VALUES ('seat.acw.timeout.sec', '30', 0, NOW());
