package com.huake.erp.wh.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 登录拦截配置
 * {@code wh.auth.exclude-paths} 是免登录白名单，开放回调等平台入口在这里登记。
 *
 * @author mcf
 * @since 2026-12-15
 */
@Component
@ConfigurationProperties(prefix = "wh.auth")
@Getter
@Setter
public class WhAuthProperties {

    /**
     * 免登录访问的路径（与代码内置默认白名单合并）
     */
    private List<String> excludePaths = new ArrayList<>();

    /**
     * 浏览器会话票据有效期（秒），默认 8 小时
     */
    private long sessionTtlSeconds = 28800L;

    /**
     * 一次性入口 code 有效期（秒），默认 60 秒
     */
    private long entryCodeTtlSeconds = 60L;

    /**
     * 是否兼容旧的 {@code ?token=} 入口（令牌只用于当次换发会话，不落浏览器）。
     * ERP 入口切到 {@code ?code=} 后应置为 false，彻底关闭带令牌的入口。
     */
    private boolean legacyTokenEntry = true;
}
