package com.huake.erp.wh.controller;

import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.auth.WhAdminGuard;
import com.huake.erp.wh.auth.WhAuthSessionService;
import com.huake.erp.wh.auth.WhTenantAdminInterceptor;
import com.huake.erp.wh.auth.WhTokenUserResolver;
import com.huake.erp.wh.config.WhAuthProperties;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhRolePermissionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * 令牌换发：一次性 code → HttpOnly 会话 Cookie，响应体不回传令牌
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhAuthControllerTest {

    @Mock
    private WhAdminGuard whAdminGuard;

    @Mock
    private WhTenantAdminInterceptor whTenantAdminInterceptor;

    @Mock
    private WhRolePermissionService whRolePermissionService;

    @Mock
    private WhTokenUserResolver whTokenUserResolver;

    @Mock
    private WhAuthSessionService whAuthSessionService;

    @Mock
    private WhAuthProperties whAuthProperties;

    @Mock
    private WhPlatformResolver whPlatformResolver;

    @InjectMocks
    private WhAuthController whAuthController;

    @AfterEach
    void tearDown() {
        SecurityUtil.clear();
    }

    @org.junit.jupiter.api.BeforeEach
    void stubDefaultMenuSwitch() {
        // 默认开关为 true：无角色账号仍下发工作台默认菜单（历史兼容）
        lenient().when(whPlatformResolver.config(
                org.mockito.ArgumentMatchers.eq("menu.default.when.no.role"),
                org.mockito.ArgumentMatchers.anyString())).thenReturn("true");
    }

    private SecurityUserInfo user() {
        SecurityUserInfo user = new SecurityUserInfo();
        user.setUserId(7L);
        user.setRealName("张三");
        user.setTenantId(88L);
        return user;
    }

    @Test
    @DisplayName("code 换发成功：下发 HttpOnly 会话 Cookie，响应体不含令牌")
    void exchangeIssuesHttpOnlyCookie() {
        when(whAuthSessionService.consumeEntryCode("entry-code")).thenReturn("erp-token");
        when(whTokenUserResolver.resolve("erp-token")).thenReturn(user());
        when(whAuthSessionService.createSession("erp-token")).thenReturn("session-id");
        when(whAuthSessionService.sessionTtlSeconds()).thenReturn(28800L);

        Map<String, Object> body = new HashMap<>(2);
        body.put("code", "entry-code");
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        BaseResult<Map<String, Object>> result = whAuthController.exchange(body, request, response);

        assertEquals(200, result.getCode());
        String setCookie = response.getHeader("Set-Cookie");
        assertNotNull(setCookie);
        assertTrue(setCookie.contains("WH_SESSION=session-id"));
        assertTrue(setCookie.contains("HttpOnly"));
        assertTrue(setCookie.contains("SameSite=Lax"));
        assertFalse(result.getData().containsKey("token"), "响应体不能回传令牌");
        assertFalse(result.getData().containsKey("accessToken"));
        assertEquals(7L, result.getData().get("userId"));
    }

    @Test
    @DisplayName("code 无效/已使用：401，且不下发 Cookie")
    void exchangeRejectsInvalidCode() {
        when(whAuthSessionService.consumeEntryCode("used-code")).thenReturn(null);
        when(whAuthProperties.isLegacyTokenEntry()).thenReturn(false);

        Map<String, Object> body = new HashMap<>(2);
        body.put("code", "used-code");
        MockHttpServletResponse response = new MockHttpServletResponse();

        BaseResult<Map<String, Object>> result =
                whAuthController.exchange(body, new MockHttpServletRequest(), response);

        assertEquals(401, result.getCode());
        assertNull(response.getHeader("Set-Cookie"));
        assertFalse(result.getData() != null && result.getData().containsKey("token"));
    }

    @Test
    @DisplayName("兼容期旧 token 入口：只用于换发，不落响应体")
    void legacyTokenExchangeStillIssuesCookie() {
        when(whAuthSessionService.consumeEntryCode(null)).thenReturn(null);
        when(whAuthProperties.isLegacyTokenEntry()).thenReturn(true);
        when(whTokenUserResolver.resolve("legacy-token")).thenReturn(user());
        when(whAuthSessionService.createSession("legacy-token")).thenReturn("session-id");
        when(whAuthSessionService.sessionTtlSeconds()).thenReturn(28800L);

        Map<String, Object> body = new HashMap<>(2);
        body.put("token", "legacy-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        BaseResult<Map<String, Object>> result =
                whAuthController.exchange(body, new MockHttpServletRequest(), response);

        assertEquals(200, result.getCode());
        assertTrue(response.getHeader("Set-Cookie").contains("WH_SESSION=session-id"));
        assertFalse(result.getData().containsKey("token"));
    }

    @Test
    @DisplayName("未配置过角色权限时下发工作台默认菜单（fail-close 下仍可进工作台）")
    void fallbackTenantPermsContainWorkbenchMenus() {
        when(whAuthSessionService.consumeEntryCode("entry-code")).thenReturn("erp-token");
        when(whTokenUserResolver.resolve("erp-token")).thenReturn(user());
        when(whAuthSessionService.createSession("erp-token")).thenReturn("session-id");
        when(whAuthSessionService.sessionTtlSeconds()).thenReturn(28800L);
        when(whRolePermissionService.userPerms(anyString(), any(), any())).thenReturn(null);
        lenient().when(whTenantAdminInterceptor.isBuiltinTenantAdmin(any())).thenReturn(false);

        Map<String, Object> body = new HashMap<>(2);
        body.put("code", "entry-code");
        MockHttpServletResponse response = new MockHttpServletResponse();

        BaseResult<Map<String, Object>> result =
                whAuthController.exchange(body, new MockHttpServletRequest(), response);

        @SuppressWarnings("unchecked")
        Map<String, Object> perms = (Map<String, Object>) result.getData().get("perms");
        @SuppressWarnings("unchecked")
        List<String> tenantMenus = (List<String>) ((Map<String, Object>) perms.get("TENANT")).get("menus");
        assertTrue(tenantMenus.containsAll(Arrays.asList(
                "menu.workbench.home", "menu.workbench.record", "menu.workbench.summary")));
    }

    @Test
    @DisplayName("ERP 侧签发一次性 code：未登录拒绝，已登录返回短时效 code")
    void entryCodeRequiresLogin() {
        BaseResult<Map<String, Object>> anonymous = whAuthController.entryCode();
        assertEquals(401, anonymous.getCode());

        SecurityUserInfo user = user();
        user.setAccessToken("erp-token");
        SecurityUtil.setUser(user);
        when(whAuthSessionService.createEntryCode("erp-token")).thenReturn("code-value");
        when(whAuthSessionService.entryCodeTtlSeconds()).thenReturn(60L);

        BaseResult<Map<String, Object>> result = whAuthController.entryCode();
        assertEquals(200, result.getCode());
        assertEquals("code-value", result.getData().get("code"));
        assertEquals(60L, result.getData().get("expiresIn"));
    }
}
