-- =============================================================================
-- 2026-11-26 角色菜单与按钮权限
-- 1) wh_role_permission：角色级菜单/按钮权限（scope=PLATFORM 运营后台，TENANT 企业管理）
-- 2) wh_role_access.data_scope：角色数据范围（ALL 全部 / ORG 本组织 / SELF 仅自己）
-- 执行说明：存量库执行本脚本；新库后续同步到 02_schema.sql
-- =============================================================================

CREATE TABLE IF NOT EXISTS `wh_role_permission` (
  `id` bigint NOT NULL COMMENT '主键',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户id',
  `scope` varchar(16) NOT NULL DEFAULT 'TENANT' COMMENT '授权端：PLATFORM 运营后台 / TENANT 企业管理',
  `role_id` bigint NOT NULL COMMENT 'ERP 角色id',
  `perm_key` varchar(128) NOT NULL COMMENT '权限标识：menu.xxx / btn.xxx',
  `perm_type` varchar(16) NOT NULL DEFAULT 'MENU' COMMENT '权限类型：MENU 菜单 / BUTTON 按钮',
  `create_by` bigint DEFAULT NULL COMMENT '创建人',
  `create_name` varchar(64) DEFAULT NULL COMMENT '创建人姓名',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  PRIMARY KEY (`id`),
  KEY `idx_tenant_scope_role` (`tenant_id`, `scope`, `role_id`),
  KEY `idx_perm_key` (`perm_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台-角色菜单与按钮权限';

-- 角色数据范围：可重复执行（字段已存在时跳过，不再报 Duplicate column）
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_role_access'
             AND COLUMN_NAME = 'data_scope');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_role_access` ADD COLUMN `data_scope` varchar(16) DEFAULT NULL COMMENT ''角色数据范围：ALL 全部 / DEPT 本组织 / SELF 仅自己''',
    'DO 0');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;
