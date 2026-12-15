package com.huake.erp.wh.controller;

import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.user.vo.resp.CurrUserRoleRespVo;
import com.huake.erp.wh.auth.WhAdminGuard;
import com.huake.erp.wh.auth.WhTenantAdminInterceptor;
import com.huake.erp.wh.service.WhRolePermissionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼平台登录信息
 * 用户体系与 ERP 共用，这里只把当前会话需要的展示字段回给前端
 *
 * @author mcf
 * @since 2026-11-20
 */
@Api(tags = "外呼平台-登录信息")
@RestController
@RequestMapping("/wh/auth")
public class WhAuthController {

    @Resource
    private WhAdminGuard whAdminGuard;

    @Resource
    private WhTenantAdminInterceptor whTenantAdminInterceptor;

    @Resource
    private WhRolePermissionService whRolePermissionService;

    /**
     * 当前登录人信息
     * <p>
     * platformAdmin 决定前端是否展示「管理端」入口：管理端只对平台运营白名单开放。
     */
    @ApiOperation("当前登录人")
    @GetMapping("/userinfo")
    public BaseResult<Map<String, Object>> userinfo() {
        SecurityUserInfo user = SecurityUtil.getUser();
        Map<String, Object> data = new HashMap<>(8);
        if (user == null) {
            return BaseResult.ofSuccess(data);
        }
        data.put("userId", user.getUserId());
        data.put("realName", user.getRealName());
        data.put("tenantId", user.getTenantId());
        data.put("tenantName", user.getTenantName());
        data.put("orgId", user.getOrgId());
        List<Map<String, Object>> roles = new ArrayList<>();
        List<Long> roleIds = new ArrayList<>();
        for (CurrUserRoleRespVo role : user.getRoleList()) {
            Map<String, Object> item = new HashMap<>(4);
            item.put("roleId", role.getRoleId());
            item.put("roleName", role.getRoleName());
            item.put("roleType", role.getRoleType());
            item.put("orgId", role.getOrgId());
            roles.add(item);
            if (role.getRoleId() != null) {
                roleIds.add(role.getRoleId());
            }
        }
        data.put("roles", roles);
        boolean platformAdmin = whAdminGuard.isPlatformAdmin(user);
        data.put("platformAdmin", platformAdmin);
        data.put("tenantAdmin", whTenantAdminInterceptor.isTenantAdmin(user));
        // 菜单与按钮权限：null 表示该端不限制。
        // 内置管理员（平台运营白名单、租户超管/总经理/管理员）不受角色权限限制，避免配置权限时把自己锁死；
        // 只有通过「访问设置」增量授权进来的普通角色才按角色的菜单/按钮并集生效。
        Map<String, Object> perms = new HashMap<>(4);
        String tenantId = user.getTenantId() == null ? null : String.valueOf(user.getTenantId());
        boolean builtinTenant = whTenantAdminInterceptor.isBuiltinTenantAdmin(user);
        perms.put("PLATFORM", platformAdmin ? null
                : whRolePermissionService.userPerms("PLATFORM", tenantId, roleIds));
        perms.put("TENANT", builtinTenant ? null
                : whRolePermissionService.userPerms("TENANT", tenantId, roleIds));
        data.put("perms", perms);
        return BaseResult.ofSuccess(data);
    }
}
