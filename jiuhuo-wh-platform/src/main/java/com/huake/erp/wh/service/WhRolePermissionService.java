package com.huake.erp.wh.service;

import java.util.List;
import java.util.Map;

/**
 * 角色菜单与按钮权限服务
 *
 * @author mcf
 * @since 2026-11-26
 */
public interface WhRolePermissionService {

    /**
     * 指定角色在某一端的权限（菜单 + 按钮 + 数据范围）
     */
    Map<String, Object> rolePerms(String scope, String tenantId, String roleId);

    /**
     * 保存指定角色的权限
     */
    Map<String, Object> savePerms(String scope, String tenantId, Map<String, Object> body);

    /**
     * 当前登录人所属角色聚合后的权限；返回 null 表示该租户该端还没有任何角色做过权限配置（视为不限制）
     */
    Map<String, Object> userPerms(String scope, String tenantId, List<Long> roleIds);
}
