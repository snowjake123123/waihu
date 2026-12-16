package com.huake.erp.wh.config;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.platform.WhPlatformResolver;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.schema.Column;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * 外呼平台多租户处理器
 * 与 ERP 主服务保持同一套豁免表集合，保证同一张业务表在两个服务里的租户过滤行为一致
 *
 * @author mcf
 * @since 2026-11-20
 */
@Component
@Slf4j
public class WhTenantLineHandler implements TenantLineHandler {
    private static final Set<String> TABLE = CollUtil.newHashSet("crm_duplicate_group_item",
            "sys_dict_data",
            "sys_dict_type",
            "sys_menu",
            "sys_tenant",
            "sys_tenant_expansion",
            "sys_pv_menu",
            "sys_file",
            "sys_geographical_continent",
            "sys_geographical_country",
            "sys_geographical_state",
            "sys_geographical_city",
            "sys_geographical_time_zone",
            "bp_charge_user",
            "bp_category_correlation",
            "bp_supplier_industry",
            "pd_industry_category_relation",
            "edit_record",
            "biz_exchange_rate",
            "sys_rule_bill",
            "sys_param_item",
            "pcs_re_biz_event",
            "pcs_re_variable",
            "wms_packing_parcel_group_relation",
            "wms_packing_parcel",
            "biz_factory_invoice_parcel_group_relation",
            "biz_factory_invoice_packing_parcel",
            "wms_outbound_delivery_product_sku",
            "wms_outbound_delivery_parcel",
            "wms_outbound_delivery_parcel_group",
            "wms_outbound_delivery_parcel_group_relation",
            "region_temp",
            "m_base_data",
            "m_code_rule_bill",
            "m_code_rule_segment",
            "sys_base_data",
            "m_auxiliary",
            "message_template",
            "message_jump",
            "sys_rule_bill_module",
            "sys_rule_bill_field",
            "sys_rule_field_scheme",
            "sys_rule_field",
            "sys_print_template_data",
            "sys_print_template_data_column",
            "m_metering_unit",
            "m_mail_brand",
            "sys_build_in_role",
            "sys_build_in_role_menu",
            "biz_import_batch_record",
            "crm_user_customer_threshold",
            "pd_handbook_category",
            "m_print_template",
            "mail_address_verify_record",
            "mail_contacts",
            "wms_boxing_parcel_pd",
            "sys_repeated_limit",
            "co_conference_user_dept",
            "co_conference_appointment_time",
            "mail_send_trace",
            "edm_mail_send_trace",
            "biz_factory_invoice_parcel_group_relation",
            "edm_email_sending",
            "edm_email_campaign_recipient",
            "edm_email_campaign_customer",
            "perf_indicator_appraisal_label",
            "perf_indicator_appraisal_criteria",
            "perf_indicator_appraisal_object",
            "crm_open_pool_dept_relation",
            "m_perf_indicator_weight",
            "perf_scheme_content",
            "perf_scheme_exam_candidate",
            "perf_examination_rule_snapshot",
            "perf_evaluator_obvious",
            "perf_evaluator_obvious_rule",
            "perf_evaluator_transfer_record",
            "perf_evaluator_privileged_score",
            "perf_evaluator_transfer_user",
            "perf_evaluator_obvious_score",
            "sys_account",
            "recruit_plan_interviewer",
            "recruit_plan_job_info",
            "recruit_plan_related_comment",
            "perf_scheme_carbon_copy_recipient",
            "perf_review_meeting",
            "perf_scheme_evaluative_criteria",
            "perf_evaluator_obvious_comment",
            "wms_packing_product_sku",
            "sys_exchange_rate",
            "sys_product_attribute_unit",
            "xxl_job_info",
            "xxl_job_relation",
            "region_sub",
            "region_sub_self",
            "region_parent",
            "region_parent_self",
            "sys_schedule_execute_log",
            "recruit_interview_label_relation",
            "recruit_talent_label_relation",
            "wms_declaration_documents_parcel_group_relation",
            "pd_bom_product",
            "pd_bom_category_relation",
            "pd_bom_operation_record",
            "pd_bom_auxiliary",
            "outbox_message",
            "pd_bom_auxiliary",
            "biz_production_material",
            "pm_production_requisition_material",
            "pm_outsourcing_order_finance",
            "pm_outsourcing_order_logistics",
            "pm_outsourcing_order_material",
            "pm_outsourcing_order_payment",
            "pm_outsourcing_order_product",
            "pm_outsourcing_order_trade",
            "pm_production_requisition_material",
            "mail_server_availability",
            "pm_outsourcing_issue_material",
            "pm_outsourcing_packing_parcel",
            "pm_outsourcing_packing_parcel_group_relation",
            "pm_outsourcing_outbound_material",
            "pm_outsourcing_outbound_parcel",
            "pm_outsourcing_outbound_parcel_group",
            "pm_outsourcing_outbound_parcel_group_relation",
            "sys_product_attribute_param",
            "m_logistics_company_info",
            "archive_chat_relation",
            "sys_user_client",
            "message_template_lang",
            "message_info_lang",
            "archive_chat_relation",
            "tenant_chat_quota",
            "message_info_lang",
            "mail_read_status",
            "mail_recipients_suggest",
            "edm_umail_template_share",
            "edm_umail_customer_group_share",
            "edm_umail_template_build_in",
            "edm_umail_template_share",
            "mail_recipients_suggest",
            "s_sys_custom_form_catalog",
            "sys_contract_category_relation",
            "hr_param_item",
            "sys_calendar_holiday",
            "platform_config",
            "sys_rule_field_default_hiddle",
            "marketing_exhibition",
            "marketing_exhibition_option",
            "marketing_exhibition_option_rel",
            "marketing_exhibition_session",
            "marketing_exhibition_session_partner",
            "agent_api_token",
            "sys_service_order_item",
            // 外呼平台：平台运营方需要跨租户维护账号/应用/计费规则并按指定租户出账，
            // 租户条件一律由业务代码显式传入（WhPlatformResolver / WhPlatformConsoleController）
            "wh_platform_account",
            "wh_platform_app",
            "wh_billing_rule",
            "wh_billing_usage",
            "wh_billing_invoice",
            "wh_recharge",
            "wh_account_flow",
            "wh_invoice_apply",
            "wh_reconcile_result",
            // 电话授权：平台运营方需要跨租户、按组织给坐席授权，租户条件由业务代码显式传入
            // （WhPhoneAuthServiceImpl 默认回落当前登录租户，避免未指定时串租户）
            "wh_phone_auth",
            // 管理端白名单本身是平台级配置表，不带租户过滤
            "wh_platform_admin",
            // 角色访问授权：运营端要按任意租户配置，租户条件由业务代码显式传入
            "wh_role_access",
            "wh_role_access_user",
            // 角色菜单与按钮权限：同样跨租户配置，租户条件由业务代码显式传入
            "wh_role_permission",
            // 线路能力：平台运营端跨租户维护；健康/拨测表本身没有 tenant_id，
            // 必须豁免否则租户插件会拼出非法 SQL。租户条件一律由业务代码显式过滤。
            "wh_line",
            "wh_line_number",
            "wh_line_group",
            "wh_line_health",
            "wh_line_probe",
            "wh_line_event",
            "wh_line_rate",
            "wh_line_bind"
    );
    @Override
    public Expression getTenantId() {
        // 回调、定时任务等无登录态入口会显式绑定租户，绑定值优先于登录态
        Long boundTenantId = WhPlatformResolver.boundTenantId();
        if (boundTenantId != null) {
            return new LongValue(boundTenantId);
        }
        SecurityUserInfo user = SecurityUtil.getUser();
        Long tenantId = user == null ? null : user.getTenantId();
        return new LongValue(tenantId == null ? 0L : tenantId);
    }

    @Override
    public String getTenantIdColumn() {
        return TenantLineHandler.super.getTenantIdColumn();
    }

    /**
     * 需要忽略租户条件的表
     * 1. 平台运营表：账号、应用、计费规则、用量、账单，租户条件由业务代码显式传入
     * 2. 系统公共表：菜单、字典、租户、物流公司等本身不带 tenant_id
     * 3. 显式绑定租户（回调/定时任务）时不再整体豁免，只有公共表继续豁免，避免跨租户读写
     * 4. 无登录态且未绑定租户的其它场景保持原行为（整体豁免），平台运营的后台任务依赖该行为
     *
     * @param tableName 表名
     */
    @Override
    public boolean ignoreTable(String tableName) {
        if (TenantIgnoreContext.isIgnored()) {
            return true;
        }
        if (tableName == null || tableName.isEmpty()) {
            return false;
        }
        String name = tableName.indexOf('`') >= 0 ? tableName.replace("`", "") : tableName;
        if (WhPlatformResolver.boundTenantId() != null) {
            return TABLE.contains(name);
        }
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null || user.getTenantId() == null) {
            return true;
        }
        return TABLE.contains(name);
    }
}