-- =============================================================================
-- 2026-11-26 角色访问授权
-- 1) wh_role_access：角色级开关（该角色能否登录运营平台 / 能否看到企业管理）
-- 2) wh_role_access_user：角色下具体用户的勾选（角色开关打开后，只有勾选的用户生效）
-- 执行说明：存量库执行本脚本；新库后续同步到 02_schema.sql
-- =============================================================================

CREATE TABLE IF NOT EXISTS `wh_role_access` (
  `id` bigint NOT NULL COMMENT '主键',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户id',
  `role_id` bigint NOT NULL COMMENT 'ERP 角色id',
  `role_code` varchar(128) DEFAULT NULL COMMENT '角色编码',
  `role_name` varchar(64) DEFAULT NULL COMMENT '角色名称',
  `org_id` bigint DEFAULT NULL COMMENT '角色所属组织id',
  `org_name` varchar(128) DEFAULT NULL COMMENT '角色所属组织名称',
  `platform_flag` tinyint NOT NULL DEFAULT '0' COMMENT '1=允许登录运营平台',
  `tenant_flag` tinyint NOT NULL DEFAULT '0' COMMENT '1=允许进入企业管理',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_by` bigint DEFAULT NULL COMMENT '创建人',
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  PRIMARY KEY (`id`),
  KEY `idx_tenant_role` (`tenant_id`, `role_id`),
  KEY `idx_role` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台-角色访问授权';

CREATE TABLE IF NOT EXISTS `wh_role_access_user` (
  `id` bigint NOT NULL COMMENT '主键',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户id',
  `role_id` bigint NOT NULL COMMENT 'ERP 角色id',
  `user_id` bigint NOT NULL COMMENT 'ERP 用户id',
  `user_name` varchar(64) DEFAULT NULL COMMENT '姓名',
  `platform_flag` tinyint NOT NULL DEFAULT '0' COMMENT '1=允许登录运营平台',
  `tenant_flag` tinyint NOT NULL DEFAULT '0' COMMENT '1=允许进入企业管理',
  `create_by` bigint DEFAULT NULL COMMENT '创建人',
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  PRIMARY KEY (`id`),
  KEY `idx_tenant_role_user` (`tenant_id`, `role_id`, `user_id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台-角色下可访问用户';
