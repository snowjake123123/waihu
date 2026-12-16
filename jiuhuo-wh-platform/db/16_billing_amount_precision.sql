-- =============================================================================
-- 2026-12-16 线路计费金额精度修复（D1）
-- amount 由 decimal(12,2) 放宽到 decimal(12,4)，保证 61 秒 0.132 不再落库为 0.13；
-- 同步放宽月话费、账单、账户余额/欠费等累计字段，避免按通累计丢分。
--
-- 可重复执行：MODIFY COLUMN 幂等；total_line_cost 为 15 号脚本新增列，先判断存在。
-- 执行顺序：15_line_capability.sql 之后执行本脚本。
-- =============================================================================

ALTER TABLE `wh_billing_usage`
    MODIFY COLUMN `amount` decimal(12,4) DEFAULT '0.0000' COMMENT '本条用量金额（元，4位小数）';

ALTER TABLE `wh_phone_auth`
    MODIFY COLUMN `month_fee` decimal(14,4) NOT NULL DEFAULT '0.0000' COMMENT '本月话费合计（元，4位小数）';

ALTER TABLE `wh_billing_invoice`
    MODIFY COLUMN `minute_amount` decimal(14,4) DEFAULT '0.0000' COMMENT '通话费（元）',
    MODIFY COLUMN `seat_amount` decimal(14,4) DEFAULT '0.0000' COMMENT '坐席费（元）',
    MODIFY COLUMN `monthly_amount` decimal(14,4) DEFAULT '0.0000' COMMENT '包月费（元）',
    MODIFY COLUMN `total_amount` decimal(14,4) DEFAULT '0.0000' COMMENT '账单总额（元）';

ALTER TABLE `wh_tenant_account`
    MODIFY COLUMN `balance` decimal(14,4) NOT NULL DEFAULT '0.0000' COMMENT '可用余额（元）',
    MODIFY COLUMN `credit_limit` decimal(14,4) NOT NULL DEFAULT '0.0000' COMMENT '信用额度（元）',
    MODIFY COLUMN `arrears_amount` decimal(14,4) NOT NULL DEFAULT '0.0000' COMMENT '当前欠费合计（元）';

ALTER TABLE `wh_arrears`
    MODIFY COLUMN `amount` decimal(14,4) NOT NULL DEFAULT '0.0000' COMMENT '欠费金额（元）',
    MODIFY COLUMN `paid_amount` decimal(14,4) NOT NULL DEFAULT '0.0000' COMMENT '已补缴金额（元）';

ALTER TABLE `wh_billing_rule`
    MODIFY COLUMN `min_charge` decimal(12,4) DEFAULT '0.0000' COMMENT '单次最低消费（元）';

-- total_line_cost 由 15 号脚本新增；未执行 15 时跳过，避免报错
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wh_billing_invoice'
             AND COLUMN_NAME = 'total_line_cost');
SET @s := IF(@c > 0,
    'ALTER TABLE `wh_billing_invoice` MODIFY COLUMN `total_line_cost` decimal(14,4) NOT NULL DEFAULT ''0.0000'' COMMENT ''本期线路成本合计（元）''',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
