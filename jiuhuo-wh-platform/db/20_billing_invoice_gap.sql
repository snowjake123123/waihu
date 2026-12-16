-- =============================================================================
-- 2026-12-16 账单与发票缺口（充值流水 · 统一资金流水 · 开票申请 · 账单期初期末 · 成本毛利）
-- 1) 新增 4 张表：充值 wh_recharge、账户流水 wh_account_flow、开票申请 wh_invoice_apply、
--    对账结果 wh_reconcile_result
-- 2) 存量 2 张表加列：账户累计/未出账字段；账单补期初/充值/消费/调整/期末/已开票/应付日/毛利
-- 3) 存量账户按期初余额生成一条 ADJUST 流水（幂等，仅一次），之后余额只由流水推导
-- 4) 开关 billing.invoice.v2 控制是否走新勾稽与期初期末口径
--
-- 可重复执行：CREATE TABLE IF NOT EXISTS；加列/加索引先查 information_schema；
-- 期初流水用 NOT EXISTS 保证不重复；配置不覆盖已有值。
--
-- 执行：mysql -h<host> -P<port> -u<user> -p <db> < db/20_billing_invoice_gap.sql
-- 执行顺序：19_postcall_automation.sql 之后。
-- =============================================================================

-- ------------------------------------------------------------------
-- 1. 充值流水（order_no 为幂等键）
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_recharge` (
  `id` bigint NOT NULL COMMENT '主键',
  `recharge_no` varchar(32) NOT NULL COMMENT '充值单号 RC+yyyyMMdd+序号',
  `order_no` varchar(64) NOT NULL COMMENT '外部支付单号/银行流水号（幂等键）',
  `tenant_id` bigint NOT NULL COMMENT '充值租户',
  `tenant_name` varchar(128) DEFAULT NULL,
  `org_id` bigint NOT NULL DEFAULT '0' COMMENT '归属组织，0=租户级',
  `amount` decimal(14,2) NOT NULL COMMENT '充值金额（元）',
  `gift_amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '赠送金额（元），不计入开票额',
  `channel` varchar(16) NOT NULL DEFAULT 'OFFLINE' COMMENT 'BANK/ALIPAY/WECHAT/OFFLINE线下',
  `pay_status` varchar(16) NOT NULL DEFAULT 'UNPAID' COMMENT 'UNPAID待确认/PAID已到账/FAILED失败/REFUND已退款',
  `pay_time` datetime DEFAULT NULL COMMENT '到账时间',
  `transaction_no` varchar(64) DEFAULT NULL COMMENT '渠道交易号',
  `balance_before` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '充值前余额',
  `balance_after` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '充值后余额',
  `invoice_apply_id` bigint DEFAULT NULL COMMENT '已开票申请id，可空',
  `voucher_url` varchar(500) DEFAULT NULL COMMENT '回单/凭证附件',
  `remark` varchar(255) DEFAULT NULL,
  `operator_id` bigint DEFAULT NULL COMMENT '确认到账操作人',
  `operator_name` varchar(64) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_recharge_no` (`recharge_no`),
  UNIQUE KEY `uk_recharge_order` (`order_no`,`delete_flag`),
  KEY `idx_recharge_tenant` (`tenant_id`,`pay_status`,`pay_time`),
  KEY `idx_recharge_status` (`pay_status`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='租户充值流水';

-- ------------------------------------------------------------------
-- 2. 账户统一流水（余额唯一权威来源）
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_account_flow` (
  `id` bigint NOT NULL COMMENT '主键',
  `flow_no` varchar(32) NOT NULL COMMENT '流水号 AF+yyyyMMdd+序号',
  `tenant_id` bigint NOT NULL,
  `org_id` bigint NOT NULL DEFAULT '0',
  `flow_type` varchar(16) NOT NULL COMMENT 'RECHARGE充值/CONSUME消费/ADJUST调整/REFUND退款/ARREARS_PAY欠费补缴/GIFT赠送',
  `direction` tinyint NOT NULL COMMENT '1入账 -1出账',
  `amount` decimal(14,2) NOT NULL COMMENT '发生额（正数）',
  `balance_before` decimal(14,2) NOT NULL,
  `balance_after` decimal(14,2) NOT NULL,
  `biz_type` varchar(24) DEFAULT NULL COMMENT '关联业务：RECHARGE/CALL/INVOICE/ARREARS/INIT',
  `biz_id` bigint DEFAULT NULL COMMENT '关联业务id',
  `biz_no` varchar(64) DEFAULT NULL COMMENT '关联单号（通话流水号/充值单号/账单号）',
  `period` varchar(8) DEFAULT NULL COMMENT '所属账期 yyyy-MM',
  `remark` varchar(255) DEFAULT NULL,
  `operator_id` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_flow_no` (`flow_no`),
  KEY `idx_flow_tenant_time` (`tenant_id`,`create_time`),
  KEY `idx_flow_biz` (`biz_type`,`biz_id`),
  KEY `idx_flow_period` (`tenant_id`,`period`,`flow_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='账户资金流水';

-- ------------------------------------------------------------------
-- 3. 开票申请（一张账单可分次开票，累计不超过已支付金额）
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_invoice_apply` (
  `id` bigint NOT NULL COMMENT '主键',
  `apply_no` varchar(32) NOT NULL COMMENT '申请单号 IV+yyyyMMdd+序号',
  `tenant_id` bigint NOT NULL,
  `tenant_name` varchar(128) DEFAULT NULL,
  `period` varchar(8) DEFAULT NULL COMMENT '指定账期，空=按金额自由开票',
  `bill_ids` varchar(1000) DEFAULT NULL COMMENT '关联账单id，逗号分隔',
  `invoice_type` varchar(16) NOT NULL DEFAULT 'ELECTRONIC' COMMENT 'ELECTRONIC电子普票/SPECIAL专票/NORMAL纸质普票',
  `title_type` varchar(16) NOT NULL DEFAULT 'COMPANY' COMMENT 'COMPANY企业/PERSONAL个人',
  `title` varchar(200) NOT NULL COMMENT '发票抬头',
  `tax_no` varchar(32) DEFAULT NULL COMMENT '纳税人识别号',
  `bank_name` varchar(128) DEFAULT NULL COMMENT '开户行（专票必填）',
  `bank_account` varchar(64) DEFAULT NULL COMMENT '银行账号（专票必填）',
  `reg_address` varchar(255) DEFAULT NULL COMMENT '注册地址（专票必填）',
  `reg_phone` varchar(32) DEFAULT NULL COMMENT '注册电话（专票必填）',
  `receive_email` varchar(128) DEFAULT NULL COMMENT '电子票接收邮箱',
  `receive_name` varchar(64) DEFAULT NULL COMMENT '纸质票收件人',
  `receive_phone` varchar(32) DEFAULT NULL,
  `receive_address` varchar(255) DEFAULT NULL,
  `amount` decimal(14,2) NOT NULL COMMENT '申请开票金额（不含赠送）',
  `tax_rate` decimal(5,2) DEFAULT NULL COMMENT '税率%',
  `status` varchar(16) NOT NULL DEFAULT 'APPLIED' COMMENT 'APPLIED已申请/APPROVED已审核/ISSUED已开票/REJECTED已驳回/CANCELLED已撤销',
  `invoice_no` varchar(32) DEFAULT NULL COMMENT '发票号码',
  `invoice_code` varchar(32) DEFAULT NULL COMMENT '发票代码',
  `issued_time` datetime DEFAULT NULL COMMENT '开票时间',
  `file_url` varchar(500) DEFAULT NULL COMMENT '电子票文件/寄送凭证',
  `express_no` varchar(64) DEFAULT NULL COMMENT '快递单号（纸质票）',
  `reject_reason` varchar(255) DEFAULT NULL,
  `audit_by` bigint DEFAULT NULL,
  `audit_name` varchar(64) DEFAULT NULL,
  `audit_time` datetime DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_apply_no` (`apply_no`),
  KEY `idx_apply_tenant` (`tenant_id`,`status`,`create_time`),
  KEY `idx_apply_status` (`status`,`create_time`),
  KEY `idx_apply_period` (`tenant_id`,`period`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='开票申请';

-- ------------------------------------------------------------------
-- 4. 对账结果（一次对账一行，明细以 JSON 保存，便于列表与下钻）
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `wh_reconcile_result` (
  `id` bigint NOT NULL COMMENT '主键',
  `reconcile_no` varchar(32) NOT NULL COMMENT '对账号',
  `period` varchar(8) DEFAULT NULL COMMENT '账期 yyyy-MM，按日对账时为空',
  `reconcile_date` date DEFAULT NULL COMMENT '对账日期',
  `dimension` varchar(24) NOT NULL COMMENT '维度：USAGE_BILL/BILL_ACCOUNT/COST_PROFIT/ARREARS_BILL',
  `tenants` int NOT NULL DEFAULT '0' COMMENT '参与对账租户数',
  `diff_count` int NOT NULL DEFAULT '0' COMMENT '差异笔数',
  `diff_amount` decimal(14,4) NOT NULL DEFAULT '0.0000' COMMENT '差异金额',
  `status` varchar(16) NOT NULL DEFAULT 'PASS' COMMENT 'PASS/PARTIAL/FAIL',
  `detail_json` mediumtext COMMENT '差异明细JSON',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_reconcile_no` (`reconcile_no`,`dimension`),
  KEY `idx_reconcile_period` (`period`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资金与账单对账结果';

-- ------------------------------------------------------------------
-- 5. 账户：累计与未出账字段（balance 仍是缓存，权威为流水）
-- ------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_tenant_account' AND COLUMN_NAME = 'total_recharge');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_tenant_account` ADD COLUMN `total_recharge` decimal(14,2) NOT NULL DEFAULT ''0.00'' COMMENT ''累计充值（含赠送）'' AFTER `balance`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_tenant_account' AND COLUMN_NAME = 'total_consumed');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_tenant_account` ADD COLUMN `total_consumed` decimal(14,2) NOT NULL DEFAULT ''0.00'' COMMENT ''累计消费（已出账+未出账）'' AFTER `total_recharge`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_tenant_account' AND COLUMN_NAME = 'unbilled_amount');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_tenant_account` ADD COLUMN `unbilled_amount` decimal(14,2) NOT NULL DEFAULT ''0.00'' COMMENT ''未出账消费（当期已发生未出账）'' AFTER `total_consumed`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_tenant_account' AND COLUMN_NAME = 'last_settle_time');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_tenant_account` ADD COLUMN `last_settle_time` datetime DEFAULT NULL COMMENT ''最近结算/出账时间'' AFTER `arrears_since`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ------------------------------------------------------------------
-- 6. 账单：期初/充值/消费/调整/期末/已开票/应付日/毛利/账单号
-- ------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'bill_no');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_billing_invoice` ADD COLUMN `bill_no` varchar(32) DEFAULT NULL COMMENT ''账单号 BL+yyyyMM+序号'' AFTER `org_name`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'period_start');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_billing_invoice` ADD COLUMN `period_start` date DEFAULT NULL COMMENT ''账期起（含）'' AFTER `period`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'period_end');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_billing_invoice` ADD COLUMN `period_end` date DEFAULT NULL COMMENT ''账期止（含）'' AFTER `period_start`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'period_start_balance');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_billing_invoice` ADD COLUMN `period_start_balance` decimal(14,2) NOT NULL DEFAULT ''0.00'' COMMENT ''期初余额'' AFTER `total_amount`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'recharge_amount');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_billing_invoice` ADD COLUMN `recharge_amount` decimal(14,2) NOT NULL DEFAULT ''0.00'' COMMENT ''本期充值合计（含赠送）'' AFTER `period_start_balance`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'consume_amount');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_billing_invoice` ADD COLUMN `consume_amount` decimal(14,2) NOT NULL DEFAULT ''0.00'' COMMENT ''本期消费合计（=total_amount+adjust_amount）'' AFTER `recharge_amount`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'adjust_amount');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_billing_invoice` ADD COLUMN `adjust_amount` decimal(14,2) NOT NULL DEFAULT ''0.00'' COMMENT ''本期调整（补计/冲抵，可为负）'' AFTER `consume_amount`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'period_end_balance');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_billing_invoice` ADD COLUMN `period_end_balance` decimal(14,2) NOT NULL DEFAULT ''0.00'' COMMENT ''期末余额'' AFTER `adjust_amount`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'invoice_amount');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_billing_invoice` ADD COLUMN `invoice_amount` decimal(14,2) NOT NULL DEFAULT ''0.00'' COMMENT ''已开票金额'' AFTER `period_end_balance`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'due_date');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_billing_invoice` ADD COLUMN `due_date` date DEFAULT NULL COMMENT ''应付日期'' AFTER `paid_time`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND COLUMN_NAME = 'gross_profit');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_billing_invoice` ADD COLUMN `gross_profit` decimal(14,4) NOT NULL DEFAULT ''0.0000'' COMMENT ''毛利=total_amount-total_line_cost（仅平台可见）'' AFTER `total_line_cost`',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND INDEX_NAME = 'uk_bill_no');
SET @s := IF(@c = 0, 'ALTER TABLE `wh_billing_invoice` ADD UNIQUE KEY `uk_bill_no` (`bill_no`)', 'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.STATISTICS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice' AND INDEX_NAME = 'idx_invoice_period_status');
SET @s := IF(@c = 0,
    'ALTER TABLE `wh_billing_invoice` ADD KEY `idx_invoice_period_status` (`tenant_id`,`period`,`status`)',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ------------------------------------------------------------------
-- 7. 存量账户期初流水（仅未生成过的租户，余额非 0 才生成）
-- ------------------------------------------------------------------
INSERT INTO `wh_account_flow`
  (`id`, `flow_no`, `tenant_id`, `org_id`, `flow_type`, `direction`, `amount`,
   `balance_before`, `balance_after`, `biz_type`, `biz_no`, `remark`, `create_time`)
SELECT a.`id`, CONCAT('AFINIT', a.`tenant_id`), a.`tenant_id`, 0, 'ADJUST', 1, a.`balance`,
       0.00, a.`balance`, 'INIT', NULL, '初始化期初', NOW()
FROM `wh_tenant_account` a
WHERE a.`delete_flag` = 0
  AND a.`balance` <> 0
  AND NOT EXISTS (
    SELECT 1 FROM `wh_account_flow` f
    WHERE f.`tenant_id` = a.`tenant_id` AND f.`biz_type` = 'INIT'
  );

-- ------------------------------------------------------------------
-- 8. 开关（默认开启新口径；关闭后出账行为回到旧逻辑）
-- ------------------------------------------------------------------
INSERT INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `create_time`)
SELECT 'billing.invoice.v2', 'true', 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `wh_config` WHERE `config_key` = 'billing.invoice.v2' AND `tenant_id` = 0);

INSERT INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `create_time`)
SELECT 'billing.invoice.due-days', '15', 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `wh_config` WHERE `config_key` = 'billing.invoice.due-days' AND `tenant_id` = 0);

INSERT INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `create_time`)
SELECT 'billing.invoice.pay-deduct', 'false', 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `wh_config` WHERE `config_key` = 'billing.invoice.pay-deduct' AND `tenant_id` = 0);

INSERT INTO `wh_config` (`config_key`, `config_value`, `tenant_id`, `create_time`)
SELECT 'billing.reconcile.diff-threshold', '0.01', 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `wh_config` WHERE `config_key` = 'billing.reconcile.diff-threshold' AND `tenant_id` = 0);
