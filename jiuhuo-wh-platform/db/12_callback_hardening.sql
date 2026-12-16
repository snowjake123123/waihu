-- =============================================================================
-- 12_callback_hardening.sql
-- 回调加固第二轮：转写占位表按 (tenant_id, call_record_id, delete_flag) 唯一
--
-- 背景：
-- 1. 旧实现是「先查后插」，并发回调会重复插入 PENDING 转写记录；
-- 2. 唯一键必须包含 delete_flag，否则软删后重新转写会唯一键冲突；
-- 3. 去重时优先保留有正文（full_text 非空）或已完成（status=DONE）的记录，
--    不能简单保留 id 最小行，否则可能删掉真正的转写结果。
--
-- !!! 执行前必须备份 !!!
--   mysqldump -h <host> -u <user> -p <db> wh_transcript > wh_transcript_backup_$(date +%F).sql
--
-- 执行说明：
-- 1. 脚本可重复执行；会先删除同名旧唯一键再按新列重建；
-- 2. 建议低峰执行，大表加唯一键会短暂占用 IO；
-- 3. 已在测试库执行过旧版 12 脚本的环境，可直接执行本脚本（或 13 号脚本）修正。
-- =============================================================================

-- 1. 活跃转写存在时，旧的软删副本没有保留价值，先物理清理，
--    避免「活跃行 df=0 + 软删行 df=1」并存导致后续软删撞唯一键
DELETE d
FROM wh_transcript d
JOIN wh_transcript a
  ON a.tenant_id = d.tenant_id
 AND a.call_record_id = d.call_record_id
 AND a.delete_flag = 0
WHERE d.delete_flag = 1;

-- 2. NULL 归一：NULL 不参与唯一键比较，会绕过约束
UPDATE wh_transcript SET delete_flag = 0 WHERE delete_flag IS NULL;

-- 3. 去重：按 (tenant_id, call_record_id, delete_flag) 分组，
--    优先保留有正文的行，其次保留 DONE，最后保留 id 最小行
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

-- 4. 删除旧索引（旧版唯一键不含 delete_flag，或 11 号脚本的非唯一索引）
CALL wh_drop_index_if_exists('wh_transcript', 'uk_wh_transcript_tenant_call');
CALL wh_drop_index_if_exists('wh_transcript', 'idx_wh_transcript_tenant_call');

-- 5. 重建包含 delete_flag 的唯一键，供回调 upsert 使用
CALL wh_add_index_if_absent('wh_transcript', 'uk_wh_transcript_tenant_call',
                            '`tenant_id`,`call_record_id`,`delete_flag`', 1);

-- 6. delete_flag 收紧为 NOT NULL，避免 NULL 绕过唯一约束
ALTER TABLE `wh_transcript`
    MODIFY COLUMN `delete_flag` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志 0未删除 1已删除';

DROP PROCEDURE IF EXISTS wh_add_index_if_absent;
DROP PROCEDURE IF EXISTS wh_drop_index_if_exists;
