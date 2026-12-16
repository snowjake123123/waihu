package com.huake.erp.wh.config;

import com.huake.erp.wh.auth.WhAdminInterceptor;
import com.huake.erp.wh.auth.WhAuthInterceptor;
import com.huake.erp.wh.auth.WhTenantAdminInterceptor;
import org.springframework.beans.factory.annotation.Value;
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
 * <p>
 * 跨域默认关闭（同源部署，生产用 nginx 反代 /api），仅在 {@code wh.cors.allowed-origins}
 * 显式配置白名单时放开，本地联调可在 application-local.yml 里填 http://localhost:8083。
 * </p>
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

    /** 跨域白名单：逗号分隔，留空=只允许同源 */
    @Value("${wh.cors.allowed-origins:}")
    private String allowedOrigins;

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
        String[] origins = allowedOrigins == null ? new String[0]
                : Arrays.stream(allowedOrigins.split(","))
                        .map(String::trim)
                        .filter(origin -> !origin.isEmpty())
                        .toArray(String[]::new);
        if (origins.length == 0) {
            // 默认同源：不注册任何跨域来源，浏览器跨域请求会被直接拒绝
            return;
        }
        boolean wildcard = Arrays.stream(origins).anyMatch(origin -> origin.contains("*"));
        if (wildcard) {
            // 通配符来源不能与 credentials 同时使用 allowedOrigins，需走 pattern
            registry.addMapping("/**")
                    .allowedOriginPatterns(origins)
                    .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                    .allowedHeaders("*")
                    .exposedHeaders("Authorization")
                    .allowCredentials(true)
                    .maxAge(3600);
            return;
        }
        registry.addMapping("/**")
                .allowedOrigins(origins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Authorization")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
