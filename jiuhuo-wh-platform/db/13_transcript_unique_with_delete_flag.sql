-- =============================================================================
-- 13_transcript_unique_with_delete_flag.sql
-- 适用于「已执行过旧版 12 号脚本」的环境：
-- 旧唯一键为 (tenant_id, call_record_id)，软删后会阻塞重新转写；
-- 本脚本将唯一键修正为 (tenant_id, call_record_id, delete_flag)。
--
-- !!! 执行前必须备份 !!!
--   mysqldump -h <host> -u <user> -p <db> wh_transcript > wh_transcript_backup_$(date +%F).sql
--
-- 去重策略与 12 号一致：优先保留有正文（full_text 非空）的行，其次 DONE，最后 id 最小。
-- 脚本可重复执行。
-- =============================================================================

DROP TEMPORARY TABLE IF EXISTS wh_transcript_keep;
CREATE TEMPORARY TABLE wh_transcript_keep AS
SELECT id
FROM (
    SELECT id,
           ROW_NUMBER() OVER (
               PARTITION BY tenant_id, call_record_id, delete_flag
               ORDER BY (full_text IS NOT NULL AND full_text <> '') DESC,
                        (status = 'DONE') DESC,
                        id ASC
           ) AS rn
    FROM wh_transcript
) ranked
WHERE ranked.rn = 1;

DELETE t
FROM wh_transcript t
LEFT JOIN wh_transcript_keep k ON k.id = t.id
WHERE k.id IS NULL;

DROP TEMPORARY TABLE IF EXISTS wh_transcript_keep;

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

CALL wh_drop_index_if_exists('wh_transcript', 'uk_wh_transcript_tenant_call');
CALL wh_drop_index_if_exists('wh_transcript', 'idx_wh_transcript_tenant_call');
CALL wh_add_index_if_absent('wh_transcript', 'uk_wh_transcript_tenant_call',
                            '`tenant_id`,`call_record_id`,`delete_flag`', 1);

DROP PROCEDURE IF EXISTS wh_add_index_if_absent;
DROP PROCEDURE IF EXISTS wh_drop_index_if_exists;
