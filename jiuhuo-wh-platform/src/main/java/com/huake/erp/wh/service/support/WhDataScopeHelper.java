package com.huake.erp.wh.service.support;

import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.user.vo.resp.CurrUserRoleRespVo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * 外呼数据范围与权限判定
 * 对应需求「权限与合规」：
 * 超级管理员/总经理：全量调听、抽查、导出
 * 部门主管：本部门通话
 * 员工：仅本人
 *
 * @author mcf
 * @since 2026-11-14
 */
public final class WhDataScopeHelper {

    /** 租户管理员 roleType */
    private static final Integer ROLE_TYPE_TENANT_SUPER = 1;

    /** 总经理 roleType */
    private static final Integer ROLE_TYPE_GENERAL_MANAGER = 2;

    /** 全量：本租户全部数据 */
    public static final String SCOPE_ALL = "ALL";

    /** 本组织（含组织下各部门）：历史配置里的 ORG 统一归一为该值 */
    public static final String SCOPE_DEPT = "DEPT";

    /** 仅本人 / 本坐席 */
    public static final String SCOPE_SELF = "SELF";

    private WhDataScopeHelper() {
    }

    /**
     * 当前登录用户
     */
    public static SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 数据范围：ALL 全量 / DEPT 本部门 / SELF 仅本人
     */
    public static String currentScope() {
        SecurityUserInfo user = currentUser();
        if (user == null) {
            return SCOPE_SELF;
        }
        List<CurrUserRoleRespVo> roles = user.getRoleList();
        if (roles == null || roles.isEmpty()) {
            return SCOPE_SELF;
        }
        boolean deptManager = false;
        for (CurrUserRoleRespVo role : roles) {
            Integer type = role.getRoleType();
            if (ROLE_TYPE_TENANT_SUPER.equals(type) || ROLE_TYPE_GENERAL_MANAGER.equals(type)) {
                return SCOPE_ALL;
            }
            String name = role.getRoleName() == null ? "" : role.getRoleName();
            // 与企业管理端「内置管理员」口径保持一致：管理员/总经理/负责人可看本租户全量
            if (name.contains("管理员") || name.contains("总经理") || name.contains("负责人")) {
                return SCOPE_ALL;
            }
            if (name.contains("主管") || name.contains("经理") || name.contains("总监")) {
                deptManager = true;
            }
        }
        return deptManager ? SCOPE_DEPT : SCOPE_SELF;
    }

    /**
     * 是否可全量调听/导出
     */
    public static boolean canViewAll() {
        return SCOPE_ALL.equals(currentScope());
    }

    /**
     * 是否可管理电话授权（行政管理员/总经理/部门主管）
     */
    public static boolean canManageAuth() {
        return !SCOPE_SELF.equals(currentScope());
    }

    public static Long currentUserId() {
        SecurityUserInfo user = currentUser();
        return user == null ? null : user.getUserId();
    }

    public static String currentUserName() {
        SecurityUserInfo user = currentUser();
        return user == null ? null : user.getRealName();
    }

    public static Long currentOrgId() {
        SecurityUserInfo user = currentUser();
        return user == null ? null : user.getOrgId();
    }

    /**
     * 当前账号的角色 id 列表，未登录返回空集合
     */
    public static List<Long> currentRoleIds() {
        List<Long> ids = new ArrayList<>();
        SecurityUserInfo user = currentUser();
        if (user == null) {
            return ids;
        }
        for (CurrUserRoleRespVo role : user.getRoleList()) {
            if (role.getRoleId() != null) {
                ids.add(role.getRoleId());
            }
        }
        return ids;
    }

    /**
     * 数据范围归一：ALL / DEPT / SELF；历史配置里的 ORG 视为 DEPT，非法值返回 null
     */
    public static String normalizeScope(String scope) {
        if (scope == null) {
            return null;
        }
        String value = scope.trim().toUpperCase(Locale.ROOT);
        if (SCOPE_ALL.equals(value)) {
            return SCOPE_ALL;
        }
        if (SCOPE_DEPT.equals(value) || "ORG".equals(value)) {
            return SCOPE_DEPT;
        }
        if (SCOPE_SELF.equals(value)) {
            return SCOPE_SELF;
        }
        return null;
    }

    /**
     * 多角色数据范围取最宽的一档：ALL &gt; DEPT &gt; SELF
     *
     * @param scopes 各角色配置的数据范围
     * @return 最宽范围；没有任何有效配置时返回 null
     */
    public static String widestScope(Collection<String> scopes) {
        if (scopes == null || scopes.isEmpty()) {
            return null;
        }
        String widest = null;
        for (String scope : scopes) {
            String normalized = normalizeScope(scope);
            if (normalized == null) {
                continue;
            }
            if (SCOPE_ALL.equals(normalized)) {
                return SCOPE_ALL;
            }
            if (SCOPE_DEPT.equals(normalized)) {
                widest = SCOPE_DEPT;
            } else if (widest == null) {
                widest = SCOPE_SELF;
            }
        }
        return widest;
    }
}
