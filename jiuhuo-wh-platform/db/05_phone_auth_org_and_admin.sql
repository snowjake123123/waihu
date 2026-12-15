-- =============================================================================
-- 2026-11-24 第二批改造
-- 1) 电话授权支持「跨租户 + 组织」维度授权：补 org_id / org_name
-- 2) 管理端可见范围收敛为平台运营白名单：新增 wh_platform_admin
-- 执行说明：存量库执行本脚本；新库直接执行 02_schema.sql（已同步最新结构）
-- =============================================================================

-- ------------------------------------------------------------------
-- 1. wh_phone_auth 增加组织维度
--    tenant_id 已有（BaseModel 自动填充），org_id=0 表示租户级授权
-- ------------------------------------------------------------------
ALTER TABLE `wh_phone_auth`
  ADD COLUMN `org_id` bigint NOT NULL DEFAULT 0 COMMENT '组织ID，0=租户级' AFTER `tenant_id`,
  ADD COLUMN `org_name` varchar(128) DEFAULT '' COMMENT '组织名称' AFTER `org_id`;

ALTER TABLE `wh_phone_auth`
  ADD KEY `idx_tenant_org` (`tenant_id`, `org_id`);

-- ------------------------------------------------------------------
-- 2. 平台运营白名单：只有名单内用户可见并进入管理端
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_platform_admin` (
  `id` bigint NOT NULL COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '平台运营人员用户id',
  `user_name` varchar(50) DEFAULT NULL COMMENT '姓名',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '所属租户id',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_by` bigint DEFAULT NULL COMMENT '创建人',
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_user` (`user_id`,`delete_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台管理端白名单';

-- 初始白名单：平台首个管理员账号（tenant 2111983603636174848 / 久火测试（旗舰））
INSERT INTO `wh_platform_admin` (`id`, `user_id`, `user_name`, `tenant_id`, `remark`, `create_time`, `delete_flag`)
VALUES (2131000000000000001, 2111994734351740930, '管理员', 2111983603636174848, '初始化：平台运营管理员', NOW(), 0)
ON DUPLICATE KEY UPDATE `update_time` = NOW();

-- ------------------------------------------------------------------
-- 3. 存量授权回填组织（按 ERP sys_user.org_id）
--    wh_phone_auth.org_id 默认 0；此处在应用启动后可执行一次修正，
--    本地/测试库已用 db/05_backfill_auth_org.py 按 ERP 主数据回填。
-- ------------------------------------------------------------------
