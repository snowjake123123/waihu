-- =============================================================================
-- 12_callback_hardening.sql
-- 回调加固第二轮：转写占位表按 (tenant_id, call_record_id) 唯一，支持并发 upsert
--
-- 背景：旧实现是「先查后插」，并发回调会重复插入 PENDING 转写记录；
--       现在回调改成 INSERT ... ON DUPLICATE KEY UPDATE，必须依赖唯一键兜底。
--
-- 执行说明：
-- 1. 先去重再建唯一键。保留同一 (tenant_id, call_record_id) 下 id 最小的记录，
--    其余重复记录物理删除（重复数据来自历史并发回调，内容均为占位 PENDING）；
-- 2. 脚本可重复执行；
-- 3. 建议低峰执行，大表加唯一键会短暂占用 IO。
-- =============================================================================

-- 1. 去重：同一通话同一租户只保留 id 最小的一条
DELETE t1
FROM wh_transcript t1
JOIN wh_transcript t2
  ON t1.tenant_id = t2.tenant_id
 AND t1.call_record_id = t2.call_record_id
 AND t1.id > t2.id;

DELIMITER $$

DROP PROCEDURE IF EXISTS wh_add_index_if_absent$$
CREATE PROCEDURE wh_add_index_if_absent(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64),
    IN p_columns VARCHAR(255),
    IN p_unique TINYINT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND index_name = p_index
    ) THEN
        SET @wh_ddl = CONCAT('ALTER TABLE `', p_table, '` ADD ',
                             IF(p_unique = 1, 'UNIQUE ', ''),
                             'INDEX `', p_index, '` (', p_columns, ')');
        PREPARE wh_stmt FROM @wh_ddl;
        EXECUTE wh_stmt;
        DEALLOCATE PREPARE wh_stmt;
    END IF;
END$$

DROP PROCEDURE IF EXISTS wh_drop_index_if_exists$$
CREATE PROCEDURE wh_drop_index_if_exists(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64)
)
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND index_name = p_index
    ) THEN
        SET @wh_ddl = CONCAT('ALTER TABLE `', p_table, '` DROP INDEX `', p_index, '`');
        PREPARE wh_stmt FROM @wh_ddl;
        EXECUTE wh_stmt;
        DEALLOCATE PREPARE wh_stmt;
    END IF;
END$$

DELIMITER ;

-- 2. 唯一键：回调 upsert 的依赖
CALL wh_add_index_if_absent('wh_transcript', 'uk_wh_transcript_tenant_call', '`tenant_id`,`call_record_id`', 1);

-- 3. 删除 11 号脚本创建的非唯一索引，避免重复索引拖慢写入
CALL wh_drop_index_if_exists('wh_transcript', 'idx_wh_transcript_tenant_call');

DROP PROCEDURE IF EXISTS wh_add_index_if_absent;
DROP PROCEDURE IF EXISTS wh_drop_index_if_exists;
