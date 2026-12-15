package com.huake.erp.wh.dao.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 外呼模块下拉数据源 Mapper
 * <p>
 * 直接读取系统基础数据（员工、部门、客户、供应商、物流服务商），
 * 供前端把「手填姓名/ID」改为下拉选择使用。
 *
 * @author mcf
 * @since 2026-11-18
 */
@Mapper
public interface WhSelectorMapper {

    /**
     * 员工（含所属部门）
     *
     * @param tenantId 指定租户
     * @param orgId    指定组织
     */
    @Select("<script>" +
            "SELECT u.user_id AS userId, u.real_name AS userName, u.phone_number AS phone, " +
            "u.org_id AS orgId, u.tenant_id AS tenantId, d.dept_id AS deptId, d.dept_name AS deptName " +
            "FROM sys_user u " +
            "LEFT JOIN sys_user_dept ud ON ud.user_id = u.user_id " +
            "LEFT JOIN sys_dept d ON d.dept_id = ud.dept_id AND d.delete_flag = 0 " +
            "WHERE u.delete_flag = 0 " +
            "<if test='tenantId != null and tenantId != \"\"'>" +
            "AND u.tenant_id = #{tenantId} " +
            "</if>" +
            "<if test='orgId != null and orgId != \"\" and orgId != \"0\"'>" +
            "AND u.org_id = #{orgId} " +
            "</if>" +
            "<if test='keyword != null and keyword != \"\"'>" +
            "AND (u.real_name LIKE CONCAT('%', #{keyword}, '%') OR u.phone_number LIKE CONCAT('%', #{keyword}, '%')) " +
            "</if>" +
            "ORDER BY u.user_id LIMIT 300" +
            "</script>")
    List<Map<String, Object>> selectUsers(@Param("keyword") String keyword,
                                          @Param("tenantId") String tenantId,
                                          @Param("orgId") String orgId);

    /**
     * 部门
     *
     * @param tenantId 指定租户
     * @param orgId    指定组织
     */
    @Select("<script>" +
            "SELECT d.dept_id AS deptId, d.dept_name AS deptName, d.parent_id AS parentId, d.org_id AS orgId " +
            "FROM sys_dept d " +
            "WHERE d.delete_flag = 0 " +
            "<if test='tenantId != null and tenantId != \"\"'>" +
            "AND d.tenant_id = #{tenantId} " +
            "</if>" +
            "<if test='orgId != null and orgId != \"\" and orgId != \"0\"'>" +
            "AND d.org_id = #{orgId} " +
            "</if>" +
            "<if test='keyword != null and keyword != \"\"'>" +
            "AND d.dept_name LIKE CONCAT('%', #{keyword}, '%') " +
            "</if>" +
            "ORDER BY d.dept_id LIMIT 500" +
            "</script>")
    List<Map<String, Object>> selectDepts(@Param("keyword") String keyword,
                                          @Param("tenantId") String tenantId,
                                          @Param("orgId") String orgId);

    /**
     * 客户档案（带默认联系人与手机号）
     */
    @Select("<script>" +
            "SELECT c.customer_id AS id, c.customer_name AS name, c.customer_code AS code, " +
            "c.customer_short_name AS shortName, c.customer_level AS level, " +
            "(SELECT ct.contact_name FROM sys_contact ct " +
            "  WHERE ct.module_name = 'Customer' AND ct.module_id = c.customer_id AND ct.delete_flag = 0 " +
            "  ORDER BY ct.is_default DESC, ct.contact_id ASC LIMIT 1) AS contactName, " +
            "(SELECT f.value FROM contact_type_filed_value f " +
            "  INNER JOIN sys_contact ct2 ON ct2.contact_id = f.contact_id " +
            "  WHERE ct2.module_name = 'Customer' AND ct2.module_id = c.customer_id AND ct2.delete_flag = 0 " +
            "    AND f.contact_type_code = 'PHONE' " +
            "  ORDER BY ct2.is_default DESC, f.id ASC LIMIT 1) AS contactPhone " +
            "FROM crm_customer_base c " +
            "WHERE c.delete_flag = 0 " +
            "<if test='keyword != null and keyword != \"\"'>" +
            "AND (c.customer_name LIKE CONCAT('%', #{keyword}, '%') OR c.customer_code LIKE CONCAT('%', #{keyword}, '%')) " +
            "</if>" +
            "ORDER BY c.customer_id DESC LIMIT 200" +
            "</script>")
    List<Map<String, Object>> selectCustomers(@Param("keyword") String keyword);

    /**
     * 供应商档案（带默认联系人与电话）
     */
    @Select("<script>" +
            "SELECT s.supplier_id AS id, s.supplier_name AS name, s.supplier_code AS code, " +
            "s.supplier_short_name AS shortName, " +
            "COALESCE(" +
            "  (SELECT f.value FROM contact_type_filed_value f " +
            "    INNER JOIN sys_contact ct2 ON ct2.contact_id = f.contact_id " +
            "    WHERE ct2.module_name = 'Supplier' AND ct2.module_id = s.supplier_id AND ct2.delete_flag = 0 " +
            "      AND f.contact_type_code = 'PHONE' " +
            "    ORDER BY ct2.is_default DESC, f.id ASC LIMIT 1), " +
            "  d.telephone) AS contactPhone, " +
            "(SELECT ct.contact_name FROM sys_contact ct " +
            "  WHERE ct.module_name = 'Supplier' AND ct.module_id = s.supplier_id AND ct.delete_flag = 0 " +
            "  ORDER BY ct.is_default DESC, ct.contact_id ASC LIMIT 1) AS contactName " +
            "FROM bp_supplier_archives_base s " +
            "LEFT JOIN bp_supplier_archives_details d ON d.supplier_id = s.supplier_id AND d.delete_flag = 0 " +
            "WHERE s.delete_flag = 0 " +
            "<if test='keyword != null and keyword != \"\"'>" +
            "AND (s.supplier_name LIKE CONCAT('%', #{keyword}, '%') OR s.supplier_code LIKE CONCAT('%', #{keyword}, '%')) " +
            "</if>" +
            "ORDER BY s.supplier_id DESC LIMIT 200" +
            "</script>")
    List<Map<String, Object>> selectSuppliers(@Param("keyword") String keyword);

    /**
     * 物流服务商（快递公司）
     */
    @Select("<script>" +
            "SELECT l.id AS id, l.company_name AS name, l.company_code AS code " +
            "FROM m_logistics_company_info l " +
            "WHERE l.delete_flag = 0 " +
            "<if test='keyword != null and keyword != \"\"'>" +
            "AND (l.company_name LIKE CONCAT('%', #{keyword}, '%') OR l.company_code LIKE CONCAT('%', #{keyword}, '%')) " +
            "</if>" +
            "ORDER BY l.sort ASC, l.id ASC LIMIT 100" +
            "</script>")
    List<Map<String, Object>> selectLogistics(@Param("keyword") String keyword);
}
