package com.huake.erp.wh.controller;

import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.user.vo.resp.CurrUserRoleRespVo;
import com.huake.erp.wh.auth.WhAdminGuard;
import com.huake.erp.wh.auth.WhAuthSessionService;
import com.huake.erp.wh.auth.WhTenantAdminInterceptor;
import com.huake.erp.wh.auth.WhTokenUserResolver;
import com.huake.erp.wh.config.WhAuthProperties;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhRolePermissionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.time.Duration;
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

    @Resource
    private WhTokenUserResolver whTokenUserResolver;

    @Resource
    private WhAuthSessionService whAuthSessionService;

    @Resource
    private WhAuthProperties whAuthProperties;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    /**
     * 无角色/未配置权限时的默认菜单开关配置键。
     * 默认 true：保持历史行为（普通坐席仍能看到工作台默认菜单）；
     * 置为 false 则 fail-close，无任何授权即空菜单。
     */
    private static final String DEFAULT_MENU_SWITCH = "menu.default.when.no.role";

    /**
     * 当前登录人信息
     * <p>
     * platformAdmin 决定前端是否展示「管理端」入口：管理端只对平台运营白名单开放。
     */
    @ApiOperation("当前登录人")
    @GetMapping("/userinfo")
    public BaseResult<Map<String, Object>> userinfo() {
        SecurityUserInfo user = SecurityUtil.getUser();
        return BaseResult.ofSuccess(buildUserinfo(user));
    }

    /**
     * 一次性入口 code 换发同源会话
     * <p>
     * ERP 入口只携带 {@code code}，这里消费 code（一次性）并把 ERP 令牌换成 HttpOnly 会话 Cookie，
     * 响应体只返回用户信息，不回传令牌：令牌不出现在 URL、浏览器存储与代理日志里。
     */
    @ApiOperation("一次性 code 换发会话")
    @PostMapping("/exchange")
    public BaseResult<Map<String, Object>> exchange(@RequestBody(required = false) Map<String, Object> body,
                                                    HttpServletRequest request,
                                                    HttpServletResponse response) {
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        String code = text(params.get("code"));
        String erpToken = whAuthSessionService.consumeEntryCode(code);
        if (erpToken == null) {
            // 兼容期入口：ERP 顶栏仍可能带旧参数，令牌只用于本次换发，不写浏览器
            String legacyToken = text(params.get("token"));
            if (whAuthProperties.isLegacyTokenEntry() && legacyToken != null) {
                erpToken = legacyToken;
            }
        }
        if (erpToken == null) {
            return BaseResult.ofFail(401, "入口链接已失效，请从 ERP 重新进入久火云呼");
        }
        SecurityUserInfo user = whTokenUserResolver.resolve(erpToken);
        if (user == null) {
            return BaseResult.ofFail(401, "登录状态已失效，请重新登录");
        }
        String sid = whAuthSessionService.createSession(erpToken);
        writeSessionCookie(request, response, sid, whAuthSessionService.sessionTtlSeconds());
        return BaseResult.ofSuccess(buildUserinfo(user));
    }

    /**
     * 为 ERP 入口签发一次性 code（ERP 已登录时调用，返回后拼到跳转链接上）
     */
    @ApiOperation("签发一次性入口 code")
    @PostMapping("/entry-code")
    public BaseResult<Map<String, Object>> entryCode() {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null || user.getAccessToken() == null || user.getAccessToken().trim().isEmpty()) {
            return BaseResult.ofFail(401, "登录状态已失效，请重新登录");
        }
        String code = whAuthSessionService.createEntryCode(user.getAccessToken());
        Map<String, Object> data = new HashMap<>(4);
        data.put("code", code);
        data.put("expiresIn", whAuthSessionService.entryCodeTtlSeconds());
        return BaseResult.ofSuccess(data);
    }

    /**
     * 退出登录：清掉服务端会话票据与浏览器 Cookie
     */
    @ApiOperation("退出登录")
    @PostMapping("/logout")
    public BaseResult<Map<String, Object>> logout(HttpServletRequest request, HttpServletResponse response) {
        whAuthSessionService.destroySession(readSessionCookie(request));
        writeSessionCookie(request, response, "", 0);
        Map<String, Object> data = new HashMap<>(2);
        data.put("message", "已退出");
        return BaseResult.ofSuccess(data);
    }

    /**
     * 组装登录人信息（含菜单/按钮权限）
     */
    private Map<String, Object> buildUserinfo(SecurityUserInfo user) {
        Map<String, Object> data = new HashMap<>(8);
        if (user == null) {
            return data;
        }
        data.put("userId", user.getUserId());
        data.put("realName", user.getRealName());
        data.put("tenantId", user.getTenantId());
        data.put("tenantName", user.getTenantName());
        data.put("orgId", user.getOrgId());
        List<Map<String, Object>> roles = new ArrayList<>();
        List<Long> roleIds = new ArrayList<>();
        if (user.getRoleList() != null) {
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
        }
        data.put("roles", roles);
        boolean platformAdmin = whAdminGuard.isPlatformAdmin(user);
        data.put("platformAdmin", platformAdmin);
        data.put("tenantAdmin", whTenantAdminInterceptor.isTenantAdmin(user));
        // 菜单与按钮权限：内置管理员（平台运营白名单、租户超管/总经理/管理员）显式标记为 unrestricted，
        // 其余账号按角色权限并集下发；前端 hasPerm 已改为 fail-close，缺失键一律拒绝。
        // 租户从未配置过角色权限时下发工作台默认集合，避免升级后普通坐席被整体挡在门外。
        String tenantId = user.getTenantId() == null ? null : String.valueOf(user.getTenantId());
        boolean builtinTenant = whTenantAdminInterceptor.isBuiltinTenantAdmin(user);
        Map<String, Object> perms = new HashMap<>(4);
        perms.put("PLATFORM", platformAdmin ? unrestrictedPerm()
                : orEmptyPerm(whRolePermissionService.userPerms("PLATFORM", tenantId, roleIds)));
        perms.put("TENANT", builtinTenant ? unrestrictedPerm()
                : tenantPerms(user, tenantId, roleIds));
        data.put("perms", perms);
        return data;
    }

    /**
     * 不限制：内置管理员不受角色菜单配置约束，避免配置权限时把自己锁死在门外
     */
    private Map<String, Object> unrestrictedPerm() {
        Map<String, Object> perm = new HashMap<>(2);
        perm.put("unrestricted", true);
        return perm;
    }

    /**
     * 空权限：该端没有任何授权，前端按 fail-close 全部拒绝
     */
    private Map<String, Object> orEmptyPerm(Map<String, Object> perm) {
        if (perm != null) {
            return perm;
        }
        Map<String, Object> empty = new HashMap<>(4);
        empty.put("menus", new ArrayList<String>());
        empty.put("buttons", new ArrayList<String>());
        return empty;
    }

    /**
     * 租户端权限：
     * 已配置角色权限 → 按并集严格生效（前端 fail-close）；
     * 从未配置 → 企业管理员维持不限制（与历史行为一致），
     * 普通坐席按开关 {@code menu.default.when.no.role} 决定给默认菜单还是空菜单（默认给默认菜单）。
     */
    private Map<String, Object> tenantPerms(SecurityUserInfo user, String tenantId, List<Long> roleIds) {
        Map<String, Object> perm = whRolePermissionService.userPerms("TENANT", tenantId, roleIds);
        if (perm != null) {
            return perm;
        }
        if (whTenantAdminInterceptor.isTenantAdmin(user)) {
            return unrestrictedPerm();
        }
        if (!defaultMenuEnabled(user.getTenantId())) {
            return orEmptyPerm(null);
        }
        return defaultTenantPerm();
    }

    /**
     * 无角色/无权限配置时是否下发工作台默认菜单
     */
    private boolean defaultMenuEnabled(Long tenantId) {
        // 登录换发阶段还没有绑定租户上下文，必须显式按用户所属租户读取配置
        String value = whPlatformResolver.config(tenantId, DEFAULT_MENU_SWITCH, "true");
        return !"false".equalsIgnoreCase(value == null ? "true" : value.trim())
                && !"0".equals(value == null ? "" : value.trim());
    }

    /**
     * 租户端兜底：尚未配置过角色权限时给工作台默认菜单，保持历史可用性
     */
    private Map<String, Object> defaultTenantPerm() {
        Map<String, Object> defaults = new HashMap<>(4);
        defaults.put("menus", new ArrayList<>(WhRolePermissionService.DEFAULT_TENANT_MENUS));
        defaults.put("buttons", new ArrayList<String>());
        return defaults;
    }

    /**
     * 写入会话 Cookie：HttpOnly + SameSite=Lax，跨站表单不会携带，降低 CSRF 风险
     */
    private void writeSessionCookie(HttpServletRequest request, HttpServletResponse response, String sid, long maxAgeSeconds) {
        ResponseCookie cookie = ResponseCookie.from(WhAuthSessionService.SESSION_COOKIE, sid)
                .httpOnly(true)
                .secure(request.isSecure())
                .path("/")
                .sameSite("Lax")
                .maxAge(Duration.ofSeconds(Math.max(maxAgeSeconds, 0)))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String readSessionCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (WhAuthSessionService.SESSION_COOKIE.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? null : text;
    }
}
