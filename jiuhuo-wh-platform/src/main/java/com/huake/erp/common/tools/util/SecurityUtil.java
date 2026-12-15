package com.huake.erp.common.tools.util;

import com.huake.erp.security.model.SecurityUserInfo;

/**
 * 当前登录用户工具类（外呼平台独立服务精简版）
 * 登录态由 WhAuthInterceptor 解析 ERP 共享会话后写入线程变量，
 * 业务代码统一通过该类读取，保持与 ERP 主服务一致的调用方式
 *
 * @author mcf
 * @since 2026-11-20
 */
public final class SecurityUtil {

    /**
     * 当前请求的用户线程变量
     */
    private static final ThreadLocal<SecurityUserInfo> CURRENT_USER = new ThreadLocal<>();

    private SecurityUtil() {
    }

    /**
     * 获取当前登录用户，未登录返回 null
     */
    public static SecurityUserInfo getUser() {
        return CURRENT_USER.get();
    }

    /**
     * 设置当前登录用户，由登录拦截器调用
     *
     * @param userInfo 会话用户
     */
    public static void setUser(SecurityUserInfo userInfo) {
        CURRENT_USER.set(userInfo);
    }

    /**
     * 清理线程变量，避免线程复用串号
     */
    public static void clear() {
        CURRENT_USER.remove();
    }
}
