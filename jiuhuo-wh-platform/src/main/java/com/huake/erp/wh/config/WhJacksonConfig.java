package com.huake.erp.wh.config;

import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 外呼平台 Jackson 配置
 * 统一日期输出格式，放宽入参日期解析以兼容浏览器端 ISO8601，
 * 并将 Long/long 序列化为字符串，避免雪花 ID 在浏览器 Number 精度下末位失真
 *
 * @author mcf
 * @since 2026-11-20
 */
@Configuration
public class WhJacksonConfig {

    /**
     * 注册自定义日期格式：输出 yyyy-MM-dd HH:mm:ss，输入兼容 ISO8601；
     * Long/long 统一输出字符串（19 位雪花 ID 超过 JS Number 安全整数范围）
     */
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer whJacksonDateCustomizer() {
        return builder -> {
            builder.dateFormat(new WhFlexibleDateFormat());
            builder.serializerByType(Long.class, ToStringSerializer.instance);
            builder.serializerByType(Long.TYPE, ToStringSerializer.instance);
        };
    }
}
