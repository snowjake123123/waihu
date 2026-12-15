package com.huake.erp.wh.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置
 * 先租户隔离再分页，顺序颠倒会导致分页 SQL 的 count 子句丢掉租户条件
 *
 * @author mcf
 * @since 2026-11-20
 */
@Configuration
public class WhMybatisConfig {

    /**
     * 分页与多租户拦截器
     *
     * @param tenantLineHandler 租户处理器
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor(WhTenantLineHandler tenantLineHandler) {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(tenantLineHandler));
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}
