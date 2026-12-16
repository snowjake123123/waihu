package com.huake.erp.wh.auth;

import cn.hutool.core.text.CharSequenceUtil;
import com.alibaba.fastjson2.JSON;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.annotation.Resource;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;

/**
 * 登录态拦截器
 * 从 Authorization 头解析 ERP 令牌并写入线程变量，未登录直接返回 401 让前端跳转登录
 *
 * @author mcf
 * @since 2026-11-20
 */
@Component
@Slf4j
public class WhAuthInterceptor implements HandlerInterceptor {

    /** 标准鉴权头 */
    private static final String HEADER_AUTHORIZATION = "Authorization";

    /** 令牌前缀 */
    private static final String TOKEN_PREFIX = "Bearer ";

    /** 未登录状态码 */
    private static final int UNAUTHORIZED_CODE = 401;

    @Resource
    private WhTokenUserResolver tokenUserResolver;

    @Resource
    private WhAuthSessionService whAuthSessionService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String token = resolveToken(request);
        SecurityUserInfo user = tokenUserResolver.resolve(token);
        if (user == null) {
            writeUnauthorized(response);
            return false;
        }
        SecurityUtil.setUser(user);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        SecurityUtil.clear();
        TenantIgnoreContext.clear();
    }

    /**
     * 解析令牌：优先 Authorization / token 头（CLI、开放接口），其次 HttpOnly 会话 Cookie。
     * 浏览器端不再把 ERP 令牌写进 localStorage，Cookie 里只有服务端签发的随机会话票据。
     */
    private String resolveToken(HttpServletRequest request) {
        String authorization = request.getHeader(HEADER_AUTHORIZATION);
        if (CharSequenceUtil.isBlank(authorization)) {
            authorization = request.getHeader("token");
        }
        if (CharSequenceUtil.isNotBlank(authorization)) {
            return authorization.startsWith(TOKEN_PREFIX)
                    ? authorization.substring(TOKEN_PREFIX.length())
                    : authorization;
        }
        return whAuthSessionService.resolveSession(readSessionCookie(request));
    }

    /**
     * 读取会话 Cookie
     */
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

    /**
     * 输出未登录响应
     */
    private void writeUnauthorized(HttpServletResponse response) throws Exception {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        BaseResult<Void> result = BaseResult.ofFail(UNAUTHORIZED_CODE, "登录状态已失效，请重新登录");
        response.getWriter().write(JSON.toJSONString(result));
    }
}
