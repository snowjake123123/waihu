-- =============================================================================
-- 2026-12-16 Q1 账户流水精度修复
-- wh_account_flow 的发生额与前后余额原为 decimal(14,2)，计费为 4 位，
-- 0.075 被四舍五入成 0.08，导致余额（99.775）与流水净额（99.76）账实不平。
-- 本脚本把流水金额列放宽到 decimal(14,4)，与 wh_tenant_account.balance、
-- wh_billing_usage.amount（16 号脚本已放宽）保持一致。
--
-- 可重复执行：MODIFY COLUMN 幂等，重复执行不会报错、不会改数据。
-- 执行顺序：20_billing_invoice_gap.sql（建表）之后执行。
-- =============================================================================

ALTER TABLE `wh_account_flow`
    MODIFY COLUMN `amount` decimal(14,4) NOT NULL COMMENT '发生额（正数，4位小数）',
    MODIFY COLUMN `balance_before` decimal(14,4) NOT NULL COMMENT '变动前余额（4位小数）',
    MODIFY COLUMN `balance_after` decimal(14,4) NOT NULL COMMENT '变动后余额（4位小数）';
