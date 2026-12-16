-- =============================================================================
-- 11_hardening_indexes.sql
-- 第一轮稳态加固：给高频查询补 tenant_id 打头的复合索引
--
-- 说明：
-- 1. 多租户插件会把 tenant_id 条件加到几乎所有业务 SQL 上，原有单列索引
--    （call_time / caller_user_id 等）无法同时利用租户条件，数据量上来后
--    容易退化为大范围扫描；
-- 2. 脚本可重复执行：索引已存在时跳过，不会报错；
-- 3. 建议在业务低峰执行，大表加索引会短暂占用 IO。
-- =============================================================================

DELIMITER $$

DROP PROCEDURE IF EXISTS wh_add_index_if_absent$$
CREATE PROCEDURE wh_add_index_if_absent(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64),
    IN p_columns VARCHAR(255)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND index_name = p_index
    ) THEN
        SET @wh_ddl = CONCAT('ALTER TABLE `', p_table, '` ADD INDEX `', p_index, '` (', p_columns, ')');
        PREPARE wh_stmt FROM @wh_ddl;
        EXECUTE wh_stmt;
        DEALLOCATE PREPARE wh_stmt;
    END IF;
END$$

DELIMITER ;

-- 通话记录：列表、超时收口、按坐席/部门、号码回溯、回调对账
CALL wh_add_index_if_absent('wh_call_record', 'idx_wh_record_tenant_time', '`tenant_id`,`call_time`');
CALL wh_add_index_if_absent('wh_call_record', 'idx_wh_record_tenant_status_time', '`tenant_id`,`status`,`call_time`');
CALL wh_add_index_if_absent('wh_call_record', 'idx_wh_record_tenant_caller_time', '`tenant_id`,`caller_user_id`,`call_time`');
CALL wh_add_index_if_absent('wh_call_record', 'idx_wh_record_tenant_org_time', '`tenant_id`,`caller_org_id`,`call_time`');
CALL wh_add_index_if_absent('wh_call_record', 'idx_wh_record_tenant_callee', '`tenant_id`,`callee_phone`');
CALL wh_add_index_if_absent('wh_call_record', 'idx_wh_record_tenant_platform', '`tenant_id`,`platform_call_id`');

-- 转写稿：按通话查转写、按租户清理到期正文
CALL wh_add_index_if_absent('wh_transcript', 'idx_wh_transcript_tenant_call', '`tenant_id`,`call_record_id`');

-- 配置：租户级配置读取（uk_key 是 config_key 在前，租户条件无法走前缀）
CALL wh_add_index_if_absent('wh_config', 'idx_wh_config_tenant_key', '`tenant_id`,`config_key`');

-- 任务名单：按任务分页、按通话记录回写拨打状态
CALL wh_add_index_if_absent('wh_call_task_customer', 'idx_wh_task_customer_tenant_task', '`tenant_id`,`task_id`,`dial_status`');
CALL wh_add_index_if_absent('wh_call_task_customer', 'idx_wh_task_customer_tenant_record', '`tenant_id`,`call_record_id`');

DROP PROCEDURE IF EXISTS wh_add_index_if_absent;
