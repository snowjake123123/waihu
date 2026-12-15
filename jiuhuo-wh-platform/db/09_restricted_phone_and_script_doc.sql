-- =============================================================================
-- 2026-12-10 第四批改造
-- 1) 受限电话（黑名单）：号码级拦截台账，支持「提醒后可强制拨 / 直接拦截」两种策略，
--    任务名单批量导入时可自动剔除命中号码
-- 2) 话术文档：电销话术沉淀，按场景分类，通话中可快捷查看
-- 执行说明：存量库执行本脚本；新库需同步并入 02_schema.sql
-- =============================================================================

-- ------------------------------------------------------------------
-- 1. 受限电话台账
--    号码明文存储（拨号时必须比对），列表展示由前端脱敏为 138****8000
--    phone_suffix 存后 8 位，导入命中判定用它做等值匹配，避免函数索引
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_restricted_phone` (
  `id` bigint NOT NULL COMMENT '主键',
  `phone` varchar(20) NOT NULL COMMENT '受限号码（明文，页面脱敏展示）',
  `phone_suffix` varchar(8) NOT NULL DEFAULT '' COMMENT '号码后 8 位，导入命中匹配用',
  `company_name` varchar(200) DEFAULT NULL COMMENT '关联公司/档案名称',
  `contact_name` varchar(64) DEFAULT NULL COMMENT '联系人',
  `restrict_reason` varchar(255) DEFAULT NULL COMMENT '限制原因',
  `source` varchar(32) NOT NULL DEFAULT 'MANUAL' COMMENT '来源：MANUAL手工添加 / IMPORT导入命中 / COMPLAINT投诉 / CUSTOMER客户要求',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人ID',
  `operator_name` varchar(64) DEFAULT NULL COMMENT '操作人姓名',
  `effective_time` datetime DEFAULT NULL COMMENT '生效时间',
  `status` varchar(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE生效中 / RELEASED已解除',
  `release_time` datetime DEFAULT NULL COMMENT '解除时间',
  `release_by` bigint DEFAULT NULL COMMENT '解除人ID',
  `release_by_name` varchar(64) DEFAULT NULL COMMENT '解除人姓名',
  `release_remark` varchar(255) DEFAULT NULL COMMENT '解除说明（保留审计痕迹）',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  PRIMARY KEY (`id`),
  KEY `idx_rp_phone` (`tenant_id`,`phone`),
  KEY `idx_rp_suffix` (`tenant_id`,`phone_suffix`,`status`),
  KEY `idx_rp_status` (`tenant_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台-受限电话';

-- ------------------------------------------------------------------
-- 2. 话术文档
--    version 用字符串（参考稿是 v3.2 这种次版本号），编辑内容时自动升次版本
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_script_doc` (
  `id` bigint NOT NULL COMMENT '主键',
  `doc_name` varchar(120) NOT NULL COMMENT '文档名称',
  `summary` varchar(255) DEFAULT NULL COMMENT '开场白/内容摘要',
  `scene` varchar(64) DEFAULT NULL COMMENT '适用场景',
  `version` varchar(16) NOT NULL DEFAULT 'v1.0' COMMENT '版本号，形如 v3.2',
  `content` mediumtext COMMENT '话术正文',
  `status` varchar(16) NOT NULL DEFAULT 'DRAFT' COMMENT '状态：ENABLED启用 / DRAFT草稿',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  PRIMARY KEY (`id`),
  KEY `idx_sd_name` (`tenant_id`,`doc_name`),
  KEY `idx_sd_scene` (`tenant_id`,`scene`),
  KEY `idx_sd_status` (`tenant_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台-话术文档';

-- ------------------------------------------------------------------
-- 3. 默认策略：提醒后可强制拨（WARN）
--    直接拦截 = BLOCK；配置项按租户存 wh_config，缺省按 WARN 处理
-- ------------------------------------------------------------------
INSERT INTO `wh_config` (`id`, `config_key`, `config_value`, `tenant_id`, `updated_time`)
SELECT 3100000000000000001, 'wh.restricted.dial.strategy', 'WARN', 0, NOW()
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM `wh_config` WHERE `config_key` = 'wh.restricted.dial.strategy' AND `tenant_id` = 0
);
