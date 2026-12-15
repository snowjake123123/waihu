-- =====================================================================
-- 久火外呼平台 · 迁移结果校验：两库行数逐一对比，应完全相同
-- =====================================================================

SELECT '表名' AS tbl, '新库行数' AS new_cnt, 'ERP库行数' AS old_cnt
UNION ALL
SELECT 'wh_attention_list' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_attention_list`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_attention_list`) AS old_cnt;
SELECT 'wh_billing_invoice' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_billing_invoice`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_billing_invoice`) AS old_cnt;
SELECT 'wh_billing_rule' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_billing_rule`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_billing_rule`) AS old_cnt;
SELECT 'wh_billing_usage' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_billing_usage`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_billing_usage`) AS old_cnt;
SELECT 'wh_call_analysis' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_call_analysis`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_call_analysis`) AS old_cnt;
SELECT 'wh_call_record' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_call_record`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_call_record`) AS old_cnt;
SELECT 'wh_call_task' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_call_task`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_call_task`) AS old_cnt;
SELECT 'wh_call_task_customer' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_call_task_customer`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_call_task_customer`) AS old_cnt;
SELECT 'wh_config' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_config`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_config`) AS old_cnt;
SELECT 'wh_config_audit' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_config_audit`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_config_audit`) AS old_cnt;
SELECT 'wh_customer_problem' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_customer_problem`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_customer_problem`) AS old_cnt;
SELECT 'wh_daily_summary' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_daily_summary`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_daily_summary`) AS old_cnt;
SELECT 'wh_followup_log' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_followup_log`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_followup_log`) AS old_cnt;
SELECT 'wh_knowledge_doc' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_knowledge_doc`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_knowledge_doc`) AS old_cnt;
SELECT 'wh_operation_audit' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_operation_audit`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_operation_audit`) AS old_cnt;
SELECT 'wh_phone_auth' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_phone_auth`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_phone_auth`) AS old_cnt;
SELECT 'wh_platform_account' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_platform_account`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_platform_account`) AS old_cnt;
SELECT 'wh_platform_app' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_platform_app`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_platform_app`) AS old_cnt;
SELECT 'wh_problem_cluster' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_problem_cluster`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_problem_cluster`) AS old_cnt;
SELECT 'wh_record_retention' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_record_retention`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_record_retention`) AS old_cnt;
SELECT 'wh_reply_task' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_reply_task`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_reply_task`) AS old_cnt;
SELECT 'wh_requirement' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_requirement`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_requirement`) AS old_cnt;
SELECT 'wh_transcript' AS tbl, (SELECT COUNT(*) FROM `jiuhuo_wh`.`wh_transcript`) AS new_cnt, (SELECT COUNT(*) FROM `jh-erp-tmp3`.`wh_transcript`) AS old_cnt;