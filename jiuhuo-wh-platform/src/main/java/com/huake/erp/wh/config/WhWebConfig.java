package com.huake.erp.wh.config;

import com.huake.erp.wh.auth.WhAdminInterceptor;
import com.huake.erp.wh.auth.WhAuthInterceptor;
import com.huake.erp.wh.auth.WhTenantAdminInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.annotation.Resource;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Web 配置
 * 独立平台需要单独部署域名，先放开跨域以便前端直连；生产可通过网关收敛
 *
 * @author mcf
 * @since 2026-11-20
 */
@Configuration
public class WhWebConfig implements WebMvcConfigurer {

    /**
     * 内置免登录白名单：开放回调必须免登录，否则线路平台无法回调
     */
    private static final String[] DEFAULT_EXCLUDE_PATHS = {
            "/actuator/**",
            "/error",
            "/wh/open/**",
            // 历史线路可能是按旧地址配置的，保留免登录入口（同样走签名校验）
            "/wh/call/cdr-callback",
            // 一次性 code 换发会话 / 退出登录：换发前本来就没有登录态
            "/wh/auth/exchange",
            "/wh/auth/logout"
    };

    @Resource
    private WhAuthInterceptor whAuthInterceptor;

    @Resource
    private WhAdminInterceptor whAdminInterceptor;

    @Resource
    private WhTenantAdminInterceptor whTenantAdminInterceptor;

    @Resource
    private WhAuthProperties whAuthProperties;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        Set<String> excludePaths = new LinkedHashSet<>(Arrays.asList(DEFAULT_EXCLUDE_PATHS));
        if (whAuthProperties.getExcludePaths() != null) {
            excludePaths.addAll(whAuthProperties.getExcludePaths());
        }
        registry.addInterceptor(whAuthInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(excludePaths.toArray(new String[0]));
        // 管理端能力（云账号/应用坐席/计费账单/跨租户授权/平台字典）只对平台运营白名单开放
        registry.addInterceptor(whAdminInterceptor)
                .addPathPatterns(
                        "/wh/platform/**",
                        // 租户名单属于平台运营数据，工作台端只需要组织字典
                        "/wh/meta/tenants",
                        "/wh/auth/page",
                        "/wh/auth/save",
                        "/wh/auth/toggleStatus",
                        "/wh/auth/delete",
                        "/wh/auth/quota",
                        "/wh/auth/statistics",
                        "/wh/auth/statistics/**"
                );
        // 企业控制台（客户管理员）：本租户数据域，普通坐席不可进入
        registry.addInterceptor(whTenantAdminInterceptor)
                .addPathPatterns("/wh/tenant/**");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Authorization")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
