-- =============================================================================
-- 2026-12-09 第三批改造
-- 1) 坐席授权增加「所属应用」维度：运营端按租户分配应用与坐席总数，
--    企业端再把坐席逐个落到「应用 + 组织」上（wh_phone_auth.app_id）
-- 2) 计费容错：新增租户资金账户与欠费流水，通话结算时余额不足只记欠费、不中断通话
-- 执行说明：存量库执行本脚本；新库需同步并入 02_schema.sql
-- =============================================================================

-- ------------------------------------------------------------------
-- 1. wh_phone_auth 增加应用维度
--    app_id 关联 wh_platform_app.id；老数据为空表示未绑定应用（按租户级配额兜底）
-- ------------------------------------------------------------------
ALTER TABLE `wh_phone_auth`
  ADD COLUMN `app_id` bigint DEFAULT NULL COMMENT '绑定应用ID（wh_platform_app.id）' AFTER `org_name`,
  ADD COLUMN `app_name` varchar(128) DEFAULT '' COMMENT '应用名称快照' AFTER `app_id`;

ALTER TABLE `wh_phone_auth`
  ADD KEY `idx_tenant_app` (`tenant_id`, `app_id`);

-- ------------------------------------------------------------------
-- 2. 租户资金账户：预存余额 + 信用额度 + 累计欠费
--    扣费顺序：余额 → 信用额度 → 欠费（欠费不影响正在进行的通话）
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_tenant_account` (
  `id` bigint NOT NULL COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `tenant_name` varchar(128) DEFAULT NULL COMMENT '租户名称快照',
  `balance` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '可用余额（元）',
  `credit_limit` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '信用额度（元），余额不足时允许透支的额度',
  `arrears_amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '当前欠费合计（元）',
  `arrears_since` datetime DEFAULT NULL COMMENT '首次欠费时间',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：1正常 2欠费停用（仅限制新外呼）',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_by` bigint DEFAULT NULL COMMENT '创建人',
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_account_tenant` (`tenant_id`,`delete_flag`),
  KEY `idx_account_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台-租户资金账户';

-- ------------------------------------------------------------------
-- 3. 欠费流水：一条通话一条记录，结算时余额与信用额度都不足以覆盖的部分
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_arrears` (
  `id` bigint NOT NULL COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `tenant_name` varchar(128) DEFAULT NULL COMMENT '租户名称快照',
  `org_id` bigint NOT NULL DEFAULT '0' COMMENT '组织ID，0=租户级',
  `call_record_id` bigint DEFAULT NULL COMMENT '通话记录ID',
  `call_no` varchar(64) DEFAULT NULL COMMENT '通话流水号',
  `caller_user_id` bigint DEFAULT NULL COMMENT '主叫坐席用户ID',
  `caller_user_name` varchar(64) DEFAULT NULL COMMENT '主叫坐席姓名',
  `period` varchar(16) DEFAULT NULL COMMENT '账期 yyyy-MM',
  `amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '欠费金额（元）',
  `paid_amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '已补缴金额（元）',
  `status` varchar(16) NOT NULL DEFAULT 'UNPAID' COMMENT '状态：UNPAID 未结清 / PAID 已结清',
  `source` varchar(32) DEFAULT 'CALL' COMMENT '来源：CALL 通话欠费 / MANUAL 手工调整',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_arrears_call` (`call_record_id`,`delete_flag`),
  KEY `idx_arrears_tenant` (`tenant_id`,`status`),
  KEY `idx_arrears_period` (`tenant_id`,`period`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台-欠费流水';

-- ------------------------------------------------------------------
-- 4. 存量租户补账户记录（余额 0、信用额度 0，运营端可再调）
-- ------------------------------------------------------------------
INSERT INTO `wh_tenant_account` (`id`, `tenant_id`, `tenant_name`, `balance`, `credit_limit`, `arrears_amount`, `status`, `create_time`, `delete_flag`)
SELECT 3000000000000000000 + (@row := @row + 1), t.tenant_id, MAX(t.org_name), 0.00, 0.00, 0.00, 1, NOW(), 0
FROM (
  SELECT DISTINCT tenant_id, org_name FROM `wh_phone_auth` WHERE tenant_id > 0 AND delete_flag = 0
) t
CROSS JOIN (SELECT @row := 0) r
GROUP BY t.tenant_id
ON DUPLICATE KEY UPDATE `update_time` = NOW();

-- ------------------------------------------------------------------
-- 5. 存量授权补应用归属（保证「已用坐席」按应用统计时不漏计）
--    顺序：单应用租户整体归入 → 按组织匹配 → 兜底取该租户最早的应用
-- ------------------------------------------------------------------
UPDATE `wh_phone_auth` a
JOIN (
  SELECT tenant_id, MIN(id) AS aid, COUNT(*) AS c
  FROM `wh_platform_app` WHERE delete_flag = 0 GROUP BY tenant_id HAVING c = 1
) t ON a.tenant_id = t.tenant_id
SET a.app_id = t.aid
WHERE a.delete_flag = 0 AND (a.app_id IS NULL OR a.app_id = 0);

UPDATE `wh_phone_auth` a
JOIN `wh_platform_app` p
  ON p.tenant_id = a.tenant_id AND p.org_id = a.org_id AND p.delete_flag = 0 AND p.org_id > 0
SET a.app_id = p.id
WHERE a.delete_flag = 0 AND (a.app_id IS NULL OR a.app_id = 0);

UPDATE `wh_phone_auth` a
JOIN (
  SELECT tenant_id, MIN(id) AS aid FROM `wh_platform_app` WHERE delete_flag = 0 GROUP BY tenant_id
) t ON a.tenant_id = t.tenant_id
SET a.app_id = t.aid
WHERE a.delete_flag = 0 AND (a.app_id IS NULL OR a.app_id = 0);

UPDATE `wh_phone_auth` a
JOIN `wh_platform_app` p ON a.app_id = p.id
SET a.app_name = p.app_name
WHERE a.delete_flag = 0 AND (a.app_name IS NULL OR a.app_name = '');

