package com.huake.erp.wh.auth;

import com.alibaba.fastjson2.JSON;
import com.huake.erp.model.base.response.BaseResult;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;

/**
 * 管理端权限拦截器
 * <p>
 * 只对平台运营接口生效（云账号/应用坐席/计费/跨租户授权/平台字典），
 * 工作台端的坐席业务接口不经过这里，普通坐席不受影响。
 *
 * @author mcf
 * @since 2026-11-24
 */
@Component
public class WhAdminInterceptor implements HandlerInterceptor {

    @Resource
    private WhAdminGuard whAdminGuard;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (whAdminGuard.isPlatformAdmin()) {
            return true;
        }
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        BaseResult<Void> result = BaseResult.ofFail(WhAdminRequiredException.CODE, new WhAdminRequiredException().getMessage());
        response.getWriter().write(JSON.toJSONString(result));
        return false;
    }
}
