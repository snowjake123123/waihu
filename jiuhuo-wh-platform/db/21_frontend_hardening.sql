-- =============================================================================
-- 2026-12-16 前端加固（权限 fail-close · 档案归属单一来源 · 通话结束防篡改）
-- 1) wh_call_record 增加 answer_time（接通时间），挂断时长按服务端时间计算
-- 2) target_type 注释与代码统一为 CUSTOMER/SUPPLIER/LOGISTICS/OTHER；
--    历史 CARRIER / DEALINGS 不迁移，读取与筛选时由代码兼容
-- 3) 工作台菜单权限 fail-close 前置数据：给已配置过 TENANT 权限的角色补齐
--    menu.workbench.* 默认菜单，避免升级后普通坐席被挡在工作台外
--
-- 可重复执行：加列先查 information_schema；权限补齐用 NOT EXISTS 去重。
--
-- 执行：mysql -h<host> -P<port> -u<user> -p <db> < db/21_frontend_hardening.sql
-- 执行顺序：20_billing_invoice_gap.sql 之后。
-- =============================================================================

-- ------------------------------------------------------------------
-- 1. 通话记录：接通时间（服务端计时基准）
-- ------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_call_record' AND COLUMN_NAME = 'answer_time');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_call_record` ADD COLUMN `answer_time` datetime DEFAULT NULL COMMENT ''接通时间（服务端计时基准，空表示未接通）'' AFTER `call_end_time`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ------------------------------------------------------------------
-- 2. 档案归属注释收敛到单一来源（取值兼容见 WhTargetType）
-- ------------------------------------------------------------------
ALTER TABLE `wh_call_record`
  MODIFY COLUMN `target_type` varchar(20) NOT NULL DEFAULT 'OTHER'
  COMMENT '档案归属：CUSTOMER客户/SUPPLIER供货商/LOGISTICS承运商/OTHER其他（历史 CARRIER→LOGISTICS、DEALINGS→OTHER 读取兼容）';

ALTER TABLE `wh_erp_writeback_log`
  MODIFY COLUMN `target_type` varchar(20) NOT NULL DEFAULT 'OTHER'
  COMMENT '写回对象：CUSTOMER/SUPPLIER/LOGISTICS/OTHER（历史 CARRIER/DEALINGS 读取兼容）';

-- ------------------------------------------------------------------
-- 3. 工作台菜单默认权限：只补齐「已配置过 TENANT 权限」的角色
--    （从未配置过的租户由后端下发默认工作台菜单，不在这里造数据）
-- ------------------------------------------------------------------
INSERT INTO `wh_role_permission`
  (`id`, `tenant_id`, `scope`, `role_id`, `perm_key`, `perm_type`, `create_name`, `create_time`, `delete_flag`)
SELECT UUID_SHORT(), t.tenant_id, 'TENANT', t.role_id, k.perm_key, 'MENU', 'system-migration', NOW(), 0
FROM (SELECT DISTINCT tenant_id, role_id FROM `wh_role_permission`
      WHERE scope = 'TENANT' AND delete_flag = 0) t
CROSS JOIN (
  SELECT 'menu.workbench.home' AS perm_key
  UNION ALL SELECT 'menu.workbench.task'
  UNION ALL SELECT 'menu.workbench.record'
  UNION ALL SELECT 'menu.workbench.restricted'
  UNION ALL SELECT 'menu.workbench.script'
  UNION ALL SELECT 'menu.workbench.dashboard'
  UNION ALL SELECT 'menu.workbench.analysis'
  UNION ALL SELECT 'menu.workbench.requirement'
  UNION ALL SELECT 'menu.workbench.summary'
  UNION ALL SELECT 'menu.workbench.reply'
) k
WHERE NOT EXISTS (
  SELECT 1 FROM `wh_role_permission` p
  WHERE p.tenant_id = t.tenant_id AND p.scope = 'TENANT' AND p.role_id = t.role_id
    AND p.perm_key = k.perm_key AND p.delete_flag = 0
);
