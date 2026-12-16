package com.huake.erp.wh.support;

import java.util.Locale;

/**
 * 配置项脱敏工具
 *
 * <p>{@code wh_config} 里同时存业务参数和线路/AI 密钥。配置列表对普通登录用户开放，
 * 必须按配置键识别敏感项后脱敏，只保留前后各 4 位便于运维核对。</p>
 *
 * @author mcf
 * @since 2026-12-15
 */
public final class WhSecretMask {

    /**
     * 敏感配置键片段（小写匹配）
     */
    private static final String[] SENSITIVE_KEY_PARTS = {
            "secret", "password", "passwd", "token", "accesskey", "access_key", "access-key",
            "apikey", "api_key", "api-key", "privatekey", "private_key", "private-key",
            "credential", "signkey", "sign_key", "sign.key"
    };

    private WhSecretMask() {
    }

    /**
     * 配置键是否属于敏感项
     *
     * @param configKey 配置键
     * @return 是否敏感
     */
    public static boolean isSensitiveKey(String configKey) {
        if (configKey == null || configKey.trim().isEmpty()) {
            return false;
        }
        String key = configKey.toLowerCase(Locale.ROOT);
        for (String part : SENSITIVE_KEY_PARTS) {
            if (key.contains(part)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否形如脱敏占位值（前后各最多 8 位，中间连续 4 个以上星号）。
     * 只用于敏感配置键，避免误伤正常包含星号的口令。
     *
     * @param value 配置值
     * @return 是否脱敏占位
     */
    public static boolean isMaskedValue(String value) {
        return value != null && value.matches("^.{0,8}\\*{4,}.{0,8}$");
    }

    /**
     * 脱敏：长度不足 8 位直接全掩码，否则保留前后各 4 位
     *
     * @param value 原值
     * @return 脱敏值
     */
    public static String mask(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        if (value.length() <= 8) {
            return "******";
        }
        return value.substring(0, 4) + "****" + value.substring(value.length() - 4);
    }
}
