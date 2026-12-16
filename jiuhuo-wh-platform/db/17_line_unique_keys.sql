-- =============================================================================
-- 2026-12-16 线路编码/号码逻辑删除安全唯一键
-- 目标：line_code、phone_no 在“未删除”范围内唯一；逻辑删除后可重新创建，
--       再次删除也不会因 (code, delete_flag) 唯一键冲突。
-- 方案：新增 STORED 生成列，未删除时等于业务键，删除后为 NULL；
--       MySQL 唯一索引允许多个 NULL，从而只约束活跃行。
--
-- 可重复执行；已有重复活跃数据时唯一键会创建失败，需先清理重复行。
-- 执行顺序：15_line_capability.sql 之后。
-- =============================================================================

-- wh_line.line_code
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_line'
             AND COLUMN_NAME = 'active_line_code');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_line` ADD COLUMN `active_line_code` varchar(64) GENERATED ALWAYS AS (CASE WHEN `delete_flag` = 0 THEN `line_code` ELSE NULL END) STORED COMMENT ''仅未删除行参与唯一约束''',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_line'
             AND INDEX_NAME = 'uk_line_code_active');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_line` ADD UNIQUE KEY `uk_line_code_active` (`active_line_code`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- wh_line_number.phone_no
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_line_number'
             AND COLUMN_NAME = 'active_phone_no');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_line_number` ADD COLUMN `active_phone_no` varchar(32) GENERATED ALWAYS AS (CASE WHEN `delete_flag` = 0 THEN `phone_no` ELSE NULL END) STORED COMMENT ''仅未删除行参与唯一约束''',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_line_number'
             AND INDEX_NAME = 'uk_number_active');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_line_number` ADD UNIQUE KEY `uk_number_active` (`active_phone_no`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
