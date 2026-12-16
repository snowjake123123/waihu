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
     * 工作台默认菜单：租户在该端还没有任何权限配置时的最小可用集合。
     * <p>
     * 前端权限已改为 fail-close（未配置即拒绝），后端不能再用 null 表示「不限制」，
     * 否则升级后所有普通坐席都会被挡在工作台外；这里给出与历史行为一致的默认集合：
     * 工作台 10 个页面可见，管理端菜单仍需显式授权。
     */
    List<String> DEFAULT_TENANT_MENUS = List.of(
            "menu.workbench.home",
            "menu.workbench.task",
            "menu.workbench.record",
            "menu.workbench.restricted",
            "menu.workbench.script",
            "menu.workbench.dashboard",
            "menu.workbench.analysis",
            "menu.workbench.requirement",
            "menu.workbench.summary",
            "menu.workbench.reply"
    );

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
