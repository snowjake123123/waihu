package com.huake.erp.wh.service;

import java.util.List;
import java.util.Map;

/**
 * 角色访问授权 Service
 * <p>
 * scope=PLATFORM 管运营后台（谁能进运营端），scope=TENANT 管企业管理（谁能看到企业后台的管理菜单）。
 *
 * @author mcf
 * @since 2026-11-26
 */
public interface WhRoleAccessService {

    /**
     * 角色列表（角色级开关状态 + 已勾选人数）
     *
     * @param scope    PLATFORM / TENANT
     * @param tenantId 租户id
     * @param keyword  角色名/编码搜索
     */
    List<Map<String, Object>> roles(String scope, String tenantId, String keyword);

    /**
     * 指定角色下的用户列表（带该用户当前是否被勾选）
     *
     * @param scope    PLATFORM / TENANT
     * @param tenantId 租户id
     * @param roleId   角色id
     */
    List<Map<String, Object>> roleUsers(String scope, String tenantId, String roleId);

    /**
     * 保存授权：角色开关 + 角色下用户勾选
     * <p>
     * items 中带 users 的角色才会重写用户勾选，未带的角色保留原有勾选。
     *
     * @param scope    PLATFORM / TENANT
     * @param tenantId 租户id
     * @param items    角色数组，每项 { roleId, roleName, roleCode, orgId, orgName, enabled, users?:[{userId, userName, allowed}] }
     */
    Map<String, Object> save(String scope, String tenantId, List<Map<String, Object>> items);
}
