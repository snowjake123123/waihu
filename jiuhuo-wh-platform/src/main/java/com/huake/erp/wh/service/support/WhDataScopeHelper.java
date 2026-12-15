package com.huake.erp.wh.service.support;

import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.user.vo.resp.CurrUserRoleRespVo;

import java.util.List;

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

    private static final String SCOPE_ALL = "ALL";

    private static final String SCOPE_DEPT = "DEPT";

    private static final String SCOPE_SELF = "SELF";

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
}
