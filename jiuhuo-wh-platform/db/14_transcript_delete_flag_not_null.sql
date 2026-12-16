-- =============================================================================
-- 14_transcript_delete_flag_not_null.sql
-- 适用于「已执行过 12/13 号脚本、唯一键已包含 delete_flag」的环境：
-- 1. 清理「存在活跃行时仍保留的软删副本」，避免批量软删通话时撞唯一键；
-- 2. 将 delete_flag 收紧为 NOT NULL DEFAULT 0，避免 NULL 绕过唯一约束。
--
-- !!! 执行前必须备份 !!!
--   mysqldump -h <host> -u <user> -p <db> wh_transcript > wh_transcript_backup_$(date +%F).sql
--
-- 脚本可重复执行。
-- =============================================================================

-- 1. 活跃转写存在时，旧的软删副本没有保留价值，先物理清理
DELETE d
FROM wh_transcript d
JOIN wh_transcript a
  ON a.tenant_id = d.tenant_id
 AND a.call_record_id = d.call_record_id
 AND a.delete_flag = 0
WHERE d.delete_flag = 1;

-- 2. NULL 归一，避免 NULL 绕过唯一约束
UPDATE wh_transcript SET delete_flag = 0 WHERE delete_flag IS NULL;

-- 3. 归一后可能产生同键重复，保留有正文 > DONE > id 最小的行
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

-- 4. delete_flag 收紧为 NOT NULL
ALTER TABLE `wh_transcript`
    MODIFY COLUMN `delete_flag` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志 0未删除 1已删除';
