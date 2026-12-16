-- =============================================================================
-- 2026-12-16 线路能力一期
-- 1) 新增 8 张线路表：档案、号码池、主备组、健康快照、拨测明细、事件审计、成本费率、绑定
-- 2) 存量 5 张表按设计加列（全部可空或带默认值，旧代码不读即无影响）
-- 3) 平台开关写入 wh_config，默认关闭选路，保证升级后存量拨号行为不变
--
-- 可重复执行：建表使用 CREATE TABLE IF NOT EXISTS；加列/加索引先查
-- information_schema，再以 PREPARE 动态执行，已存在则跳过；配置使用 INSERT IGNORE，
-- 不覆盖运营已手工调整的值。
--
-- 执行：mysql -h<host> -P<port> -u<user> -p <db> < db/15_line_capability.sql
-- 编号说明：11-14 为后端加固脚本（含 wh_transcript 唯一键调整），本脚本不修改 wh_transcript，
-- 与加固脚本互不依赖，按编号顺序执行 15 即可。
-- 新库请同步把 8 张新表并入 02_schema.sql（本脚本同样可重复执行）
-- =============================================================================

-- ------------------------------------------------------------------
-- 1. 线路档案
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_line` (
  `id` bigint NOT NULL COMMENT '主键',
  `line_code` varchar(64) NOT NULL COMMENT '线路编码，全局唯一，如 SH-TEL-01',
  `line_name` varchar(128) NOT NULL COMMENT '线路名称',
  `line_type` varchar(24) NOT NULL DEFAULT 'CLOUD_API' COMMENT '类型：CLOUD_API云API/SIP_TRUNK中继/GATEWAY自建网关',
  `provider` varchar(32) NOT NULL COMMENT '线路商：TENCENT_TCCC/ALI_CCC/GENERIC_HTTP',
  `account_id` bigint NOT NULL COMMENT '所属线路商账号 wh_platform_account.id',
  `app_id` bigint DEFAULT NULL COMMENT '绑定应用 wh_platform_app.id，可空',
  `group_id` bigint DEFAULT NULL COMMENT '主备组 wh_line_group.id，可空=不参与切换',
  `group_role` varchar(16) DEFAULT 'PRIMARY' COMMENT '组内角色：PRIMARY主/BACKUP备',
  `priority` int NOT NULL DEFAULT '100' COMMENT '数值小者优先，同组内用于选主与负载',
  `weight` int NOT NULL DEFAULT '1' COMMENT '加权轮询权重',
  `owner_type` varchar(16) NOT NULL DEFAULT 'PLATFORM' COMMENT '归属类型：PLATFORM平台自持/TENANT租户专属',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '归属租户，0=平台通用',
  `org_id` bigint DEFAULT '0' COMMENT '归属组织，0=租户级',
  `org_name` varchar(128) DEFAULT NULL COMMENT '组织名称冗余',
  `owner_user_id` bigint DEFAULT NULL COMMENT '归属人（维护责任人）',
  `owner_user_name` varchar(64) DEFAULT NULL COMMENT '归属人姓名冗余',
  `concurrency_limit` int NOT NULL DEFAULT '0' COMMENT '并发上限（路），0=不限',
  `qps_limit` int NOT NULL DEFAULT '0' COMMENT '每秒呼叫上限，0=不限',
  `region` varchar(64) DEFAULT NULL COMMENT '线路地域/落地城市',
  `direction` varchar(16) NOT NULL DEFAULT 'OUT' COMMENT '能力方向：OUT外呼/IN呼入/BOTH双向',
  `protocol_json` text COMMENT '协议参数JSON（endpoint/action/version/超时/重试等）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `remark` varchar(255) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `active_line_code` varchar(64) GENERATED ALWAYS AS (CASE WHEN `delete_flag` = 0 THEN `line_code` ELSE NULL END) STORED COMMENT '仅未删除行参与唯一约束',
  PRIMARY KEY (`id`),
  -- 逻辑删除安全唯一键：删除后 active_line_code 为 NULL，可重复创建同一编码
  UNIQUE KEY `uk_line_code_active` (`active_line_code`),
  KEY `idx_line_tenant_org` (`tenant_id`,`org_id`,`status`),
  KEY `idx_line_group` (`group_id`,`group_role`,`priority`),
  KEY `idx_line_account` (`account_id`),
  KEY `idx_line_owner` (`owner_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼线路（中继）档案';

-- ------------------------------------------------------------------
-- 2. 号码（DID）池
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_line_number` (
  `id` bigint NOT NULL COMMENT '主键',
  `line_id` bigint NOT NULL COMMENT '所属线路',
  `phone_no` varchar(32) NOT NULL COMMENT '外显号码',
  `number_type` varchar(16) NOT NULL DEFAULT 'DID' COMMENT 'DID固话/400/MOBILE手机号',
  `area_code` varchar(16) DEFAULT NULL COMMENT '区号/归属地编码',
  `is_default` tinyint NOT NULL DEFAULT '0' COMMENT '是否该线路默认外显 1是',
  `bind_seat_id` bigint DEFAULT NULL COMMENT '专属坐席，空=线路共享',
  `max_concurrency` int NOT NULL DEFAULT '0' COMMENT '该号码并发上限，0=不限',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1可用 0停用',
  `remark` varchar(255) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `active_phone_no` varchar(32) GENERATED ALWAYS AS (CASE WHEN `delete_flag` = 0 THEN `phone_no` ELSE NULL END) STORED COMMENT '仅未删除行参与唯一约束',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_number_active` (`active_phone_no`),
  KEY `idx_number_line_status` (`line_id`,`status`,`is_default`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='线路号码池';

-- ------------------------------------------------------------------
-- 3. 主备组
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_line_group` (
  `id` bigint NOT NULL COMMENT '主键',
  `group_code` varchar(64) NOT NULL COMMENT '组编码',
  `group_name` varchar(128) NOT NULL COMMENT '组名称',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '归属租户，0=平台通用',
  `org_id` bigint DEFAULT '0' COMMENT '归属组织',
  `active_line_id` bigint DEFAULT NULL COMMENT '当前生效线路（主）',
  `select_mode` varchar(24) NOT NULL DEFAULT 'PRIORITY' COMMENT '选路策略：PRIORITY优先级/WEIGHTED加权/ROUND_ROBIN轮询',
  `failover_mode` varchar(24) NOT NULL DEFAULT 'AUTO' COMMENT '故障切换：AUTO自动/MANUAL人工',
  `failback_mode` varchar(24) NOT NULL DEFAULT 'MANUAL' COMMENT '回切：AUTO自动/MANUAL人工',
  `fail_threshold` int NOT NULL DEFAULT '3' COMMENT '连续失败次数阈值（切换）',
  `recover_threshold` int NOT NULL DEFAULT '3' COMMENT '连续成功次数阈值（回切）',
  `recover_stable_sec` int NOT NULL DEFAULT '300' COMMENT '回切前需稳定时长（秒）',
  `switch_cooldown_sec` int NOT NULL DEFAULT '60' COMMENT '两次切换最小间隔（防抖）',
  `last_switch_time` datetime DEFAULT NULL COMMENT '最近一次切换时间',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `remark` varchar(255) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_group_code` (`group_code`),
  KEY `idx_group_tenant` (`tenant_id`,`org_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='线路主备组与切换策略';

-- ------------------------------------------------------------------
-- 4. 健康快照（1 条/线路）
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_line_health` (
  `id` bigint NOT NULL COMMENT '主键',
  `line_id` bigint NOT NULL COMMENT '线路id',
  `state` varchar(16) NOT NULL DEFAULT 'UNKNOWN' COMMENT 'UNKNOWN/HEALTHY/DEGRADED/OFFLINE/RECOVERING',
  `success_count` int NOT NULL DEFAULT '0' COMMENT '窗口内成功次数',
  `fail_count` int NOT NULL DEFAULT '0' COMMENT '窗口内失败次数',
  `consecutive_fail` int NOT NULL DEFAULT '0' COMMENT '连续失败次数',
  `consecutive_success` int NOT NULL DEFAULT '0' COMMENT '连续成功次数',
  `fail_rate` decimal(5,2) NOT NULL DEFAULT '0.00' COMMENT '窗口失败率%',
  `avg_rtt_ms` int DEFAULT NULL COMMENT '平均探测耗时ms',
  `last_probe_time` datetime DEFAULT NULL COMMENT '最近拨测时间',
  `last_success_time` datetime DEFAULT NULL COMMENT '最近成功时间',
  `last_fail_time` datetime DEFAULT NULL COMMENT '最近失败时间',
  `last_error_code` varchar(64) DEFAULT NULL COMMENT '最近失败码',
  `last_error_msg` varchar(255) DEFAULT NULL COMMENT '最近失败原因',
  `concurrency_used` int NOT NULL DEFAULT '0' COMMENT '当前并发占用',
  `state_change_time` datetime DEFAULT NULL COMMENT '状态变更时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_health_line` (`line_id`),
  KEY `idx_health_state` (`state`,`state_change_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='线路健康状态快照';

-- ------------------------------------------------------------------
-- 5. 拨测明细
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_line_probe` (
  `id` bigint NOT NULL COMMENT '主键',
  `line_id` bigint NOT NULL COMMENT '线路id',
  `probe_no` varchar(32) NOT NULL COMMENT '拨测编号',
  `probe_type` varchar(16) NOT NULL DEFAULT 'TCP' COMMENT 'TCP端口/HTTP接口/TEST_CALL试呼',
  `trigger_type` varchar(16) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL手动/SCHEDULE巡检/CALLBACK回调触发',
  `target` varchar(128) DEFAULT NULL COMMENT '探测目标（host:port / url / 测试号码）',
  `result` varchar(16) NOT NULL COMMENT 'SUCCESS/FAIL',
  `rtt_ms` int DEFAULT NULL COMMENT '耗时ms',
  `error_code` varchar(64) DEFAULT NULL,
  `error_msg` varchar(255) DEFAULT NULL,
  `cost` decimal(10,4) NOT NULL DEFAULT '0.0000' COMMENT '试呼产生的成本（元），非试呼为0',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人，自动/巡检为空',
  `operator_name` varchar(64) DEFAULT NULL,
  `probe_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `remark` varchar(255) DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_probe_no` (`probe_no`),
  KEY `idx_probe_line_time` (`line_id`,`probe_time`),
  KEY `idx_probe_result` (`result`,`probe_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='线路拨测明细';

-- ------------------------------------------------------------------
-- 6. 状态变更与切换审计
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_line_event` (
  `id` bigint NOT NULL COMMENT '主键',
  `line_id` bigint NOT NULL COMMENT '线路id',
  `group_id` bigint DEFAULT NULL COMMENT '相关主备组',
  `event_type` varchar(24) NOT NULL COMMENT 'STATE_CHANGE/SWITCH/FAILBACK/ENABLE/DISABLE/RATE_CHANGE',
  `from_state` varchar(16) DEFAULT NULL COMMENT '变更前状态',
  `to_state` varchar(16) DEFAULT NULL COMMENT '变更后状态',
  `from_line_id` bigint DEFAULT NULL COMMENT '切换前主线路',
  `to_line_id` bigint DEFAULT NULL COMMENT '切换后主线路',
  `reason` varchar(255) DEFAULT NULL COMMENT '触发原因',
  `source` varchar(16) NOT NULL DEFAULT 'SYSTEM' COMMENT 'SYSTEM自动/MANUAL人工',
  `operator_id` bigint DEFAULT NULL,
  `operator_name` varchar(64) DEFAULT NULL,
  `event_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` bigint NOT NULL DEFAULT '0',
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_event_line_time` (`line_id`,`event_time`),
  KEY `idx_event_group_time` (`group_id`,`event_time`),
  KEY `idx_event_type` (`event_type`,`event_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='线路事件与切换审计';

-- ------------------------------------------------------------------
-- 7. 线路成本费率
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_line_rate` (
  `id` bigint NOT NULL COMMENT '主键',
  `line_id` bigint NOT NULL COMMENT '线路id',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '适用租户，0=通用',
  `direction` varchar(16) NOT NULL DEFAULT 'OUT' COMMENT 'OUT外呼/IN呼入',
  `bill_unit` varchar(16) NOT NULL DEFAULT 'SLICE6' COMMENT 'SLICE6按6秒切片/CALL按次（MINUTE 仅历史数据）',
  `bill_step` int NOT NULL DEFAULT '6' COMMENT '计费切片步长（秒），一期固定 6，禁止配 60',
  `unit_price` decimal(12,6) NOT NULL DEFAULT '0.000000' COMMENT '单位成本（元/分钟，按 6 秒切片折算：单价/10）',
  `min_bill_sec` int NOT NULL DEFAULT '30' COMMENT '最低计费时长（秒），仅对已接通话单生效',
  `min_charge` decimal(12,4) NOT NULL DEFAULT '0.0000' COMMENT '单次最低成本（元），与切片金额取大',
  `cross_period` varchar(16) NOT NULL DEFAULT 'SPLIT' COMMENT '跨时段计费：SPLIT按切片分段/FIRST以通话开始时段定档',
  `time_from` char(5) DEFAULT NULL COMMENT '优惠时段起 HH:mm，空=全天',
  `time_to` char(5) DEFAULT NULL COMMENT '优惠时段止 HH:mm',
  `effective_from` date DEFAULT NULL,
  `effective_to` date DEFAULT NULL,
  `priority` int NOT NULL DEFAULT '0' COMMENT '优先级，大者优先',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1生效 0停用',
  `remark` varchar(255) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_rate_line` (`line_id`,`status`,`priority`),
  KEY `idx_rate_tenant` (`tenant_id`,`effective_from`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='线路成本费率';

-- ------------------------------------------------------------------
-- 8. 坐席/任务/组织绑定
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_line_bind` (
  `id` bigint NOT NULL COMMENT '主键',
  `bind_type` varchar(16) NOT NULL COMMENT 'SEAT坐席/TASK任务/ORG组织',
  `bind_id` bigint NOT NULL COMMENT '坐席id/任务id/组织id',
  `line_id` bigint DEFAULT NULL COMMENT '绑定线路，与 group_id 二选一',
  `group_id` bigint DEFAULT NULL COMMENT '绑定主备组（推荐，切换透明）',
  `is_default` tinyint NOT NULL DEFAULT '1' COMMENT '是否默认路由',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  `org_id` bigint DEFAULT '0',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_bind_key` (`bind_type`,`bind_id`,`line_id`,`group_id`),
  KEY `idx_bind_target` (`bind_type`,`bind_id`),
  KEY `idx_bind_line` (`line_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='线路与坐席/任务/组织的绑定';

-- =============================================================================
-- 存量表加列（可空或带默认值，先扩后缩，不删列）
-- 说明：MySQL 8.0 不支持 ADD COLUMN IF NOT EXISTS，这里用 information_schema +
--       PREPARE 保证可重复执行。
-- =============================================================================

-- wh_call_record：通话事实记录线路快照
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND COLUMN_NAME = 'line_id');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_record` ADD COLUMN `line_id` bigint DEFAULT NULL COMMENT ''通话使用的线路id'' AFTER `platform_call_id`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND COLUMN_NAME = 'line_code');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_record` ADD COLUMN `line_code` varchar(64) DEFAULT NULL COMMENT ''线路编码快照'' AFTER `line_id`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND COLUMN_NAME = 'route_mode');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_record` ADD COLUMN `route_mode` varchar(16) DEFAULT NULL COMMENT ''选路方式：BOUND绑定/GROUP主备/FALLBACK兜底'' AFTER `line_code`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND INDEX_NAME = 'idx_record_line_time');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_record` ADD KEY `idx_record_line_time` (`line_id`,`call_time`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND INDEX_NAME = 'idx_record_tenant_line');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_record` ADD KEY `idx_record_tenant_line` (`tenant_id`,`line_id`,`call_time`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- wh_call_task：任务指定线路/主备组
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'line_id');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `line_id` bigint DEFAULT NULL COMMENT ''任务指定线路'' AFTER `owner_org_id`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_task' AND COLUMN_NAME = 'line_group_id');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_call_task` ADD COLUMN `line_group_id` bigint DEFAULT NULL COMMENT ''任务指定主备组'' AFTER `line_id`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- wh_billing_usage：线路成本与切片口径
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_usage' AND COLUMN_NAME = 'line_id');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_usage` ADD COLUMN `line_id` bigint DEFAULT NULL COMMENT ''线路id'' AFTER `rule_id`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_usage' AND COLUMN_NAME = 'line_rate_id');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_usage` ADD COLUMN `line_rate_id` bigint DEFAULT NULL COMMENT ''命中的线路费率id'' AFTER `line_id`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_usage' AND COLUMN_NAME = 'billable_sec');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_usage` ADD COLUMN `billable_sec` int NOT NULL DEFAULT ''0'' COMMENT ''计费时长（秒），已含最低计费时长补足'' AFTER `duration_sec`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_usage' AND COLUMN_NAME = 'billable_slices');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_usage` ADD COLUMN `billable_slices` int NOT NULL DEFAULT ''0'' COMMENT ''计费切片数（6秒/片）'' AFTER `billable_sec`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_usage' AND COLUMN_NAME = 'line_unit_price');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_usage` ADD COLUMN `line_unit_price` decimal(12,6) NOT NULL DEFAULT ''0.000000'' COMMENT ''线路单价快照（元/分钟）'' AFTER `unit_price`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_usage' AND COLUMN_NAME = 'line_cost');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_usage` ADD COLUMN `line_cost` decimal(12,6) NOT NULL DEFAULT ''0.000000'' COMMENT ''线路成本（元，6位小数）'' AFTER `amount`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_usage' AND INDEX_NAME = 'idx_usage_line');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_usage` ADD KEY `idx_usage_line` (`line_id`,`usage_date`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_usage' AND INDEX_NAME = 'idx_usage_tenant_line_period');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_usage` ADD KEY `idx_usage_tenant_line_period` (`tenant_id`,`line_id`,`period`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- wh_billing_rule：客户侧计费规则同步改为 6 秒切片口径（不重算历史）
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_rule' AND COLUMN_NAME = 'bill_step_sec');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_rule` ADD COLUMN `bill_step_sec` int NOT NULL DEFAULT ''6'' COMMENT ''计费切片步长（秒），一期 6'' AFTER `billing_mode`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_rule' AND COLUMN_NAME = 'min_bill_sec');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_rule` ADD COLUMN `min_bill_sec` int NOT NULL DEFAULT ''30'' COMMENT ''最低计费时长（秒），仅接通话单'' AFTER `free_minutes`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_rule' AND COLUMN_NAME = 'cross_period');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_rule` ADD COLUMN `cross_period` varchar(16) NOT NULL DEFAULT ''SPLIT'' COMMENT ''跨时段：SPLIT分片/FIRST起始定档'' AFTER `billing_cycle`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- wh_billing_invoice：只加成本汇总与迟到单标记，不动金额口径
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'total_line_cost');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_invoice` ADD COLUMN `total_line_cost` decimal(12,2) NOT NULL DEFAULT ''0.00'' COMMENT ''本期线路成本合计（元），用于毛利'' AFTER `total_amount`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'late_usage_count');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_invoice` ADD COLUMN `late_usage_count` int NOT NULL DEFAULT ''0'' COMMENT ''本期迟到补单条数'' AFTER `total_line_cost`', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- =============================================================================
-- 平台开关（默认值；INSERT IGNORE 不覆盖运营手工调整）
-- line.routing.enabled=false：升级后选路能力默认关闭，存量拨号链路完全不变
-- line.billing.step=6：新产生话单按 6 秒切片；改回 60 可回到旧的分钟进位口径
-- =============================================================================
INSERT IGNORE INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `updated_time`)
VALUES ('line.routing.enabled', 'false', 0, NOW());

INSERT IGNORE INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `updated_time`)
VALUES ('line.billing.step', '6', 0, NOW());

INSERT IGNORE INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `updated_time`)
VALUES ('line.probe.enabled', 'true', 0, NOW());

INSERT IGNORE INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `updated_time`)
VALUES ('line.probe.interval.sec', '300', 0, NOW());

INSERT IGNORE INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `updated_time`)
VALUES ('line.probe.testCall.enabled', 'false', 0, NOW());
