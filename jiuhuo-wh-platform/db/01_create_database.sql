-- =============================================================================
-- 外呼平台独立库初始化（<db-host>:3306 / newtest / biz-uat，MySQL 8.0.13）
-- 执行账号：root（需全局 CREATE / CREATE USER 权限）
-- 用法：mysql -h<db-host> -P3306 -uroot -p < db/01_create_database.sql
-- =============================================================================

SET NAMES utf8mb4;

-- 1) 建库
CREATE DATABASE IF NOT EXISTS `jh-wh`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

-- 2) 应用账号
CREATE USER IF NOT EXISTS 'wh_platform'@'%' IDENTIFIED BY '<db-password>';
GRANT ALL PRIVILEGES ON `jh-wh`.* TO 'wh_platform'@'%';
FLUSH PRIVILEGES;

-- 3) 自检
SELECT SCHEMA_NAME, DEFAULT_CHARACTER_SET_NAME, DEFAULT_COLLATION_NAME
FROM information_schema.SCHEMATA
WHERE SCHEMA_NAME = 'jh-wh';

SHOW GRANTS FOR 'wh_platform'@'%';

-- 4) 建表
--    依次执行 db/02_schema.sql（23 张表 / 49 条语句），或运行
--    python db/build_schema_newtest.py
-- 5) 迁移
--    python db/migrate_cross_instance.py
--    源 <erp-db-host>:6033/jh-erp-tmp3 -> 目标 <db-host>:3306/jh-wh，逐表比对行数
