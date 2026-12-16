-- =============================================================================
-- 2026-12-16 通话后处理自动化（CDR → ASR → SUMMARY → ERP_WRITEBACK）
-- 1) 新增 3 张表：流水线任务、执行明细、ERP 写回审计
-- 2) 存量 2 张表加列：通话记录后处理聚合状态 + 录音本地化标记；转写稿来源与版本
-- 3) 配置项写入 wh_config（全局行 tenant_id=0），默认只开自动转写/小结，ERP 写回默认关闭
--
-- 可重复执行：CREATE TABLE IF NOT EXISTS；加列/加索引先查 information_schema 再动态执行；
-- 配置用 NOT EXISTS 只补齐缺失项，不覆盖运营已调整的值。
--
-- 执行：mysql -h<host> -P<port> -u<user> -p <db> < db/19_postcall_automation.sql
-- 执行顺序：18_task_seat.sql 之后。
-- =============================================================================

-- ------------------------------------------------------------------
-- 1. 流水线任务（一条通话每个阶段一行，幂等键 recordId:stage）
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_postcall_task` (
  `id` bigint NOT NULL COMMENT '主键',
  `call_record_id` bigint NOT NULL COMMENT '通话记录id',
  `task_no` varchar(40) NOT NULL COMMENT '任务编号 PC+yyyyMMdd+序号',
  `stage` varchar(20) NOT NULL COMMENT '阶段：ASR/SUMMARY/ERP_WRITEBACK',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RUNNING/SUCCESS/FAILED/SKIPPED/DEAD',
  `retry_count` int NOT NULL DEFAULT '0' COMMENT '已重试次数',
  `max_retry` int NOT NULL DEFAULT '5' COMMENT '最大重试次数',
  `next_retry_time` datetime DEFAULT NULL COMMENT '下次重试时间（指数退避）',
  `error_code` varchar(48) DEFAULT NULL COMMENT '错误码：RECORDING_UNAVAILABLE/ASR_FAILED/AI_FAILED/ERP_FAILED/TIMEOUT/NO_CHANGE',
  `error_msg` varchar(500) DEFAULT NULL COMMENT '错误详情（截断）',
  `trigger_source` varchar(16) NOT NULL DEFAULT 'CALLBACK' COMMENT 'CALLBACK回调/MANUAL手动/SCHEDULE补偿',
  `start_time` datetime DEFAULT NULL COMMENT '开始执行时间',
  `finish_time` datetime DEFAULT NULL COMMENT '结束时间',
  `duration_ms` int DEFAULT NULL COMMENT '耗时ms',
  `idem_key` varchar(96) NOT NULL COMMENT '幂等键：recordId:stage',
  `input_json` json DEFAULT NULL COMMENT '输入快照（录音地址/转写版本/写回字段）',
  `output_json` json DEFAULT NULL COMMENT '输出摘要（外部任务id/写回结果）',
  `operator_id` bigint DEFAULT NULL COMMENT '手动触发人',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_postcall_idem` (`tenant_id`,`idem_key`,`delete_flag`),
  UNIQUE KEY `uk_postcall_no` (`task_no`),
  KEY `idx_postcall_status` (`tenant_id`,`stage`,`status`,`next_retry_time`),
  KEY `idx_postcall_record` (`call_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='通话后处理流水线任务';

-- ------------------------------------------------------------------
-- 2. 执行明细（排障用）
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_postcall_attempt` (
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
  KEY `idx_attempt_task` (`task_id`,`attempt_no`),
  KEY `idx_attempt_tenant_time` (`tenant_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='后处理执行明细';

-- ------------------------------------------------------------------
-- 3. ERP 写回审计（payload_hash 保证同一份内容不重复写）
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_erp_writeback_log` (
  `id` bigint NOT NULL COMMENT '主键',
  `call_record_id` bigint NOT NULL,
  `target_type` varchar(20) NOT NULL COMMENT '写回对象：CUSTOMER/SUPPLIER/LOGISTICS/OTHER（历史 CARRIER/DEALINGS 读取兼容）',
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

-- ------------------------------------------------------------------
-- 4. 通话记录：后处理聚合状态 + 录音本地化标记
-- ------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND COLUMN_NAME = 'recording_local');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_call_record` ADD COLUMN `recording_local` tinyint NOT NULL DEFAULT ''0'' COMMENT ''录音是否已本地化（ASR 前置）'' AFTER `recording_url`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND COLUMN_NAME = 'postcall_status');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_call_record` ADD COLUMN `postcall_status` varchar(16) NOT NULL DEFAULT ''NONE'' COMMENT ''NONE/PENDING/RUNNING/PARTIAL/SUCCESS/FAILED/SKIPPED'' AFTER `summary_text`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND COLUMN_NAME = 'postcall_update_time');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_call_record` ADD COLUMN `postcall_update_time` datetime DEFAULT NULL COMMENT ''后处理状态更新时间'' AFTER `postcall_status`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND INDEX_NAME = 'idx_record_postcall');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_call_record` ADD KEY `idx_record_postcall` (`tenant_id`,`postcall_status`,`postcall_update_time`)',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ------------------------------------------------------------------
-- 5. 转写稿：来源标记与版本（重新识别自增，便于小结判定输入是否变化）
-- ------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_transcript' AND COLUMN_NAME = 'source');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_transcript` ADD COLUMN `source` varchar(16) NOT NULL DEFAULT ''MANUAL'' COMMENT ''MANUAL/AUTO_PIPELINE'' AFTER `asr_provider`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_transcript' AND COLUMN_NAME = 'transcript_version');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_transcript` ADD COLUMN `transcript_version` int NOT NULL DEFAULT ''1'' COMMENT ''转写版本，重新识别自增'' AFTER `source`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ------------------------------------------------------------------
-- 6. 配置项（全局行 tenant_id=0；已存在则保留原值）
-- ------------------------------------------------------------------
INSERT INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `create_time`)
SELECT cfg.k, cfg.v, 0, NOW() FROM (
  SELECT 'postcall.autoTranscribe' AS k, 'true' AS v
  UNION ALL SELECT 'postcall.autoSummary', 'true'
  UNION ALL SELECT 'postcall.erpWriteback.enabled', 'false'
  UNION ALL SELECT 'postcall.erp.requireSummary', 'true'
  UNION ALL SELECT 'postcall.erp.pushRecording', 'false'
  UNION ALL SELECT 'postcall.maxRetry', '5'
  UNION ALL SELECT 'postcall.asr.concurrency', '4'
  UNION ALL SELECT 'postcall.ai.concurrency', '2'
  UNION ALL SELECT 'postcall.onlyConnected', 'true'
  UNION ALL SELECT 'postcall.minDurationSec', '5'
  UNION ALL SELECT 'postcall.running.timeoutMinutes', '30'
) cfg
WHERE NOT EXISTS (SELECT 1 FROM `wh_config` c WHERE c.config_key = cfg.k AND c.tenant_id = 0);
