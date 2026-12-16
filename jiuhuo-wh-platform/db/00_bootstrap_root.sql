-- =====================================================================
-- 久火外呼平台 · 独立库一键初始化（root 专用）
--
-- 为什么需要这一份：应用账号 erp-test 在 ProxySQL(6033) 上只有库级授权，
-- 无 CREATE DATABASE；本公司网络只暴露 6033（ProxySQL），3306 对内网客户端
-- 不开放，ProxySQL 的 users 表里也没有 root。因此建库只能在 MySQL 所在
-- 主机（mysql-master / <erp-db-host>）本机用 root 执行。
--
-- 执行方式（在 <erp-db-host> 本机）：
--   mysql -uroot -p'<mysql-root-password>' < 00_bootstrap_root.sql
--
-- 执行完成后，后续 02_schema / 03_migrate / 04_verify 可由应用侧
-- 通过 erp-test@6033 自动跑完（本脚本已给 erp-test 授权本库）。
-- =====================================================================

-- 1. 建库（字符集与 ERP 保持一致）
CREATE DATABASE IF NOT EXISTS `jiuhuo_wh`
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

-- 2. 建独立应用账号（部署到生产时请替换密码）
CREATE USER IF NOT EXISTS 'wh_platform'@'%' IDENTIFIED BY '<db-password>';
ALTER USER 'wh_platform'@'%' IDENTIFIED BY '<db-password>';
GRANT ALL PRIVILEGES ON `jiuhuo_wh`.* TO 'wh_platform'@'%';

-- 3. 兼容 ProxySQL 的过渡授权
--    ProxySQL 只转发已在 mysql_users 中登记过的账号，erp-test 已在其中；
--    新账号 wh_platform 需要运维在 ProxySQL 侧登记后才能经 6033 使用。
--    在登记完成前，外呼平台用 erp-test@6033 访问 jiuhuo_wh，库仍然是独立的。
GRANT ALL PRIVILEGES ON `jiuhuo_wh`.* TO 'erp-test'@'%';

FLUSH PRIVILEGES;

-- 4. 自检
SHOW DATABASES LIKE 'jiuhuo_wh';
SHOW GRANTS FOR 'erp-test'@'%';
SHOW GRANTS FOR 'wh_platform'@'%';
