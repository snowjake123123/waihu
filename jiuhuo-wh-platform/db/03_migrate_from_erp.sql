-- =====================================================================
-- 久火外呼平台 · 历史数据迁移（仅首次切换执行一次）
-- 前置：已执行 02_schema.sql 建表；源库与目标库在同一 MySQL 实例
-- 注意：把 jh-erp-tmp3 替换为实际 ERP 库名（测试/预发/生产各自一套）
-- =====================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

INSERT INTO `jiuhuo_wh`.`wh_attention_list` SELECT * FROM `jh-erp-tmp3`.`wh_attention_list`;
INSERT INTO `jiuhuo_wh`.`wh_billing_invoice` SELECT * FROM `jh-erp-tmp3`.`wh_billing_invoice`;
INSERT INTO `jiuhuo_wh`.`wh_billing_rule` SELECT * FROM `jh-erp-tmp3`.`wh_billing_rule`;
INSERT INTO `jiuhuo_wh`.`wh_billing_usage` SELECT * FROM `jh-erp-tmp3`.`wh_billing_usage`;
INSERT INTO `jiuhuo_wh`.`wh_call_analysis` SELECT * FROM `jh-erp-tmp3`.`wh_call_analysis`;
INSERT INTO `jiuhuo_wh`.`wh_call_record` SELECT * FROM `jh-erp-tmp3`.`wh_call_record`;
INSERT INTO `jiuhuo_wh`.`wh_call_task` SELECT * FROM `jh-erp-tmp3`.`wh_call_task`;
INSERT INTO `jiuhuo_wh`.`wh_call_task_customer` SELECT * FROM `jh-erp-tmp3`.`wh_call_task_customer`;
INSERT INTO `jiuhuo_wh`.`wh_config` SELECT * FROM `jh-erp-tmp3`.`wh_config`;
INSERT INTO `jiuhuo_wh`.`wh_config_audit` SELECT * FROM `jh-erp-tmp3`.`wh_config_audit`;
INSERT INTO `jiuhuo_wh`.`wh_customer_problem` SELECT * FROM `jh-erp-tmp3`.`wh_customer_problem`;
INSERT INTO `jiuhuo_wh`.`wh_daily_summary` SELECT * FROM `jh-erp-tmp3`.`wh_daily_summary`;
INSERT INTO `jiuhuo_wh`.`wh_followup_log` SELECT * FROM `jh-erp-tmp3`.`wh_followup_log`;
INSERT INTO `jiuhuo_wh`.`wh_knowledge_doc` SELECT * FROM `jh-erp-tmp3`.`wh_knowledge_doc`;
INSERT INTO `jiuhuo_wh`.`wh_operation_audit` SELECT * FROM `jh-erp-tmp3`.`wh_operation_audit`;
INSERT INTO `jiuhuo_wh`.`wh_phone_auth` SELECT * FROM `jh-erp-tmp3`.`wh_phone_auth`;
INSERT INTO `jiuhuo_wh`.`wh_platform_account` SELECT * FROM `jh-erp-tmp3`.`wh_platform_account`;
INSERT INTO `jiuhuo_wh`.`wh_platform_app` SELECT * FROM `jh-erp-tmp3`.`wh_platform_app`;
INSERT INTO `jiuhuo_wh`.`wh_problem_cluster` SELECT * FROM `jh-erp-tmp3`.`wh_problem_cluster`;
INSERT INTO `jiuhuo_wh`.`wh_record_retention` SELECT * FROM `jh-erp-tmp3`.`wh_record_retention`;
INSERT INTO `jiuhuo_wh`.`wh_reply_task` SELECT * FROM `jh-erp-tmp3`.`wh_reply_task`;
INSERT INTO `jiuhuo_wh`.`wh_requirement` SELECT * FROM `jh-erp-tmp3`.`wh_requirement`;
INSERT INTO `jiuhuo_wh`.`wh_transcript` SELECT * FROM `jh-erp-tmp3`.`wh_transcript`;

SET FOREIGN_KEY_CHECKS = 1;