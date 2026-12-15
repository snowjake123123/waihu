package com.huake.erp.wh.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * 外呼平台 HTTP 客户端配置
 * 用于调用 ERP 开放出来的主数据接口（客户/供应商/物流/部门/员工）
 *
 * @author mcf
 * @since 2026-11-20
 */
@Configuration
public class WhRestTemplateConfig {

    /**
     * ERP 主数据访问专用 RestTemplate
     * 连接超时 5 秒、读取超时 15 秒，避免拖垮工作台页面
     */
    @Bean("whRestTemplate")
    public RestTemplate whRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(15000);
        return new RestTemplate(factory);
    }
}
