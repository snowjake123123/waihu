package com.huake.erp.wh.controller;

import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.auth.WhAdminGuard;
import com.huake.erp.wh.auth.WhTenantAdminInterceptor;
import com.huake.erp.wh.service.WhRoleAccessService;
import com.huake.erp.wh.service.WhRolePermissionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 角色访问授权 Controller
 * <p>
 * 运营后台「角色管理」：给 ERP 角色打开关，再勾选角色下可登录运营平台的用户。
 * 企业后台「访问设置」：同一套数据，scope 换成 TENANT，决定谁能看到企业管理。
 *
 * @author mcf
 * @since 2026-11-26
 */
@Api(tags = "外呼平台-角色访问授权")
@RestController
@RequestMapping("/wh/access")
public class WhAccessController {

    private static final int CODE_NO_PERMISSION = 4604;

    @Resource
    private WhRoleAccessService whRoleAccessService;

    @Resource
    private WhAdminGuard whAdminGuard;

    @Resource
    private WhTenantAdminInterceptor whTenantAdminInterceptor;

    @Resource
    private WhRolePermissionService whRolePermissionService;

    /**
     * 角色列表 + 开关状态 + 已勾选人数
     */
    @ApiOperation("角色授权列表")
    @GetMapping("/roles")
    public BaseResult<List<Map<String, Object>>> roles(@RequestParam(required = false) String scope,
                                                       @RequestParam(required = false) String tenantId,
                                                       @RequestParam(required = false) String keyword) {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null) {
            return BaseResult.ofFail(401, "登录状态已失效");
        }
        String s = normalizeScope(scope);
        String tid = resolveTenant(s, tenantId, user);
        if (tid == null) {
            return BaseResult.ofFail(CODE_NO_PERMISSION, forbiddenMessage(s));
        }
        return BaseResult.ofSuccess(whRoleAccessService.roles(s, tid, keyword));
    }

    /**
     * 指定角色下的用户（带是否已勾选）
     */
    @ApiOperation("角色下用户列表")
    @GetMapping("/role-users")
    public BaseResult<List<Map<String, Object>>> roleUsers(@RequestParam String roleId,
                                                           @RequestParam(required = false) String scope,
                                                           @RequestParam(required = false) String tenantId) {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null) {
            return BaseResult.ofFail(401, "登录状态已失效");
        }
        String s = normalizeScope(scope);
        String tid = resolveTenant(s, tenantId, user);
        if (tid == null) {
            return BaseResult.ofFail(CODE_NO_PERMISSION, forbiddenMessage(s));
        }
        return BaseResult.ofSuccess(whRoleAccessService.roleUsers(s, tid, roleId));
    }

    /**
     * 保存角色授权
     * <p>
     * body: { scope: PLATFORM/TENANT, tenantId, items: [{ roleId, roleName, roleCode, orgId, orgName, enabled, users?: [{userId,userName,allowed}] }] }
     */
    @ApiOperation("保存角色授权")
    @PostMapping("/save")
    public BaseResult<Map<String, Object>> save(@RequestBody Map<String, Object> body) {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null) {
            return BaseResult.ofFail(401, "登录状态已失效");
        }
        String s = normalizeScope(body == null ? null : (String) body.get("scope"));
        Object rawTenant = body == null ? null : body.get("tenantId");
        String tenantId = rawTenant == null ? null : String.valueOf(rawTenant);
        String tid = resolveTenant(s, tenantId, user);
        if (tid == null) {
            return BaseResult.ofFail(CODE_NO_PERMISSION, forbiddenMessage(s));
        }
        Object rawItems = body == null ? null : body.get("items");
        List<Map<String, Object>> items = new ArrayList<>();
        if (rawItems instanceof List) {
            for (Object raw : (List<?>) rawItems) {
                if (raw instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> item = (Map<String, Object>) raw;
                    items.add(item);
                }
            }
        }
        return BaseResult.ofSuccess(whRoleAccessService.save(s, tid, items));
    }

    /**
     * 指定角色已配置的菜单/按钮权限
     */
    @ApiOperation("角色权限详情")
    @GetMapping("/role-perms")
    public BaseResult<Map<String, Object>> rolePerms(@RequestParam String roleId,
                                                     @RequestParam(required = false) String scope,
                                                     @RequestParam(required = false) String tenantId) {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null) {
            return BaseResult.ofFail(401, "登录状态已失效");
        }
        String s = normalizeScope(scope);
        String tid = resolveTenant(s, tenantId, user);
        if (tid == null) {
            return BaseResult.ofFail(CODE_NO_PERMISSION, forbiddenMessage(s));
        }
        return BaseResult.ofSuccess(whRolePermissionService.rolePerms(s, tid, roleId));
    }

    /**
     * 保存角色菜单/按钮权限
     * <p>
     * body: { scope, tenantId, roleId, roleName, roleCode, orgId, orgName, dataScope, keys: ['menu.xxx','btn.xxx'] }
     */
    @ApiOperation("保存角色权限")
    @PostMapping("/save-perms")
    public BaseResult<Map<String, Object>> savePerms(@RequestBody Map<String, Object> body) {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null) {
            return BaseResult.ofFail(401, "登录状态已失效");
        }
        String s = normalizeScope(body == null ? null : (String) body.get("scope"));
        Object rawTenant = body == null ? null : body.get("tenantId");
        String tenantId = rawTenant == null ? null : String.valueOf(rawTenant);
        String tid = resolveTenant(s, tenantId, user);
        if (tid == null) {
            return BaseResult.ofFail(CODE_NO_PERMISSION, forbiddenMessage(s));
        }
        return BaseResult.ofSuccess(whRolePermissionService.savePerms(s, tid, body));
    }

    private static String normalizeScope(String scope) {
        return StringUtils.hasText(scope) && "PLATFORM".equalsIgnoreCase(scope.trim()) ? "PLATFORM" : "TENANT";
    }

    /**
     * 解析本次操作的租户：PLATFORM 需平台运营权限且可指定租户；TENANT 需企业管理员且锁死本租户。
     *
     * @return 租户id；无权限返回 null
     */
    private String resolveTenant(String scope, String tenantId, SecurityUserInfo user) {
        if ("PLATFORM".equals(scope)) {
            if (!whAdminGuard.isPlatformAdmin(user)) {
                return null;
            }
            return StringUtils.hasText(tenantId) ? tenantId : String.valueOf(user.getTenantId());
        }
        if (!whTenantAdminInterceptor.isTenantAdmin(user)) {
            return null;
        }
        return String.valueOf(user.getTenantId());
    }

    private static String forbiddenMessage(String scope) {
        return "PLATFORM".equals(scope)
                ? "当前账号无运营后台权限"
                : "当前账号不是企业管理员，无法设置访问权限";
    }
}
