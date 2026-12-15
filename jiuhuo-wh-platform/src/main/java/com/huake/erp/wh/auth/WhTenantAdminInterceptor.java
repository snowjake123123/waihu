package com.huake.erp.wh.auth;

import com.alibaba.fastjson2.JSON;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.user.vo.resp.CurrUserRoleRespVo;
import com.huake.erp.wh.dao.mapper.WhRoleAccessUserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;

/**
 * 企业管理端权限拦截器
 * <p>
 * 企业管理端对企业管理员开放：
 * 1. 内置通道：租户超管 roleType=1、组织总经理 roleType=2，或角色名带管理员/总经理/负责人；
 * 2. 配置通道：「访问设置」里给角色打开「允许进入企业管理」，再勾选角色下的用户。
 * 普通坐席只能使用工作台端，避免坐席改自己的外显号码或查看企业账单。
 *
 * @author mcf
 * @since 2026-11-24
 */
@Component
public class WhTenantAdminInterceptor implements HandlerInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhTenantAdminInterceptor.class);

    /** 无企业控制台权限状态码 */
    public static final int CODE = 4604;

    @Resource
    private WhRoleAccessUserMapper whRoleAccessUserMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (isTenantAdmin(SecurityUtil.getUser())) {
            return true;
        }
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        BaseResult<Void> result = BaseResult.ofFail(CODE, "当前账号不是企业管理员，无法进入企业管理端");
        response.getWriter().write(JSON.toJSONString(result));
        return false;
    }

    /**
     * 企业管理员判定：内置角色（租户超管 / 组织总经理 / 名称含管理员·总经理·负责人），
     * 或「访问设置」里按角色 + 用户显式授权的账号
     */
    public boolean isTenantAdmin(SecurityUserInfo user) {
        if (isBuiltinTenantAdmin(user)) {
            return true;
        }
        if (user == null || user.getUserId() == null || user.getTenantId() == null) {
            return false;
        }
        try {
            return whRoleAccessUserMapper.countTenantAccess(user.getUserId(), user.getTenantId()) > 0;
        } catch (Exception e) {
            LOGGER.warn("企业管理员角色授权校验失败，按无权限处理：{}", e.getMessage());
            return false;
        }
    }

    /**
     * 内置企业管理员：租户超管 / 组织总经理 / 角色名含管理员·总经理·负责人。
     * 这类账号是企业管理端的管理者，角色菜单权限不限制它们，避免配置权限时把自己锁在门外。
     */
    public boolean isBuiltinTenantAdmin(SecurityUserInfo user) {
        if (user == null || user.getRoleList() == null) {
            return false;
        }
        for (CurrUserRoleRespVo role : user.getRoleList()) {
            Integer roleType = role.getRoleType();
            if (roleType != null && (roleType == 1 || roleType == 2)) {
                return true;
            }
            String roleName = role.getRoleName();
            if (roleName != null && (roleName.contains("管理员") || roleName.contains("总经理") || roleName.contains("负责人"))) {
                return true;
            }
        }
        return false;
    }
}
