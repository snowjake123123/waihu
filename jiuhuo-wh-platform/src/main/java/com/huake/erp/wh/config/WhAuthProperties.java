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
}
