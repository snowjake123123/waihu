package com.huake.erp.wh.support;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * 线路平台 CDR 回调签名工具
 *
 * <p>签名算法：{@code HMAC-SHA256(secret, timestamp + "\n" + nonce + "\n" + rawBody)}，
 * 以小写十六进制输出。时间戳用于限制重放窗口，报文本身允许重复投递（业务侧按通话记录幂等）。</p>
 *
 * @author mcf
 * @since 2026-12-15
 */
public final class WhCallbackSignature {

    /** 默认允许的回调时间戳偏差：5 分钟 */
    public static final long DEFAULT_TOLERANCE_MS = 5 * 60 * 1000L;

    private static final String ALGORITHM = "HmacSHA256";

    private WhCallbackSignature() {
    }

    /**
     * 计算回调签名
     *
     * @param secret 签名密钥
     * @param timestamp 时间戳（毫秒或秒，原样参与签名）
     * @param nonce 随机串，可为空
     * @param rawBody 原始请求体
     * @return 小写十六进制签名，密钥为空时返回 null
     */
    public static String sign(String secret, String timestamp, String nonce, String rawBody) {
        if (secret == null || secret.isEmpty()) {
            return null;
        }
        String canonical = (timestamp == null ? "" : timestamp)
                + "\n" + (nonce == null ? "" : nonce)
                + "\n" + (rawBody == null ? "" : rawBody);
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return toHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("回调签名计算失败", e);
        }
    }

    /**
     * 校验签名，使用常量时间比较避免时序侧信道
     *
     * @param secret 签名密钥
     * @param timestamp 时间戳
     * @param nonce 随机串
     * @param rawBody 原始请求体
     * @param signature 待校验签名
     * @return 是否匹配
     */
    public static boolean matches(String secret, String timestamp, String nonce, String rawBody, String signature) {
        if (signature == null || signature.trim().isEmpty()) {
            return false;
        }
        String expected = sign(secret, timestamp, nonce, rawBody);
        if (expected == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                signature.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 时间戳是否在允许窗口内，兼容秒级与毫秒级时间戳
     *
     * @param timestamp 时间戳文本
     * @param toleranceMs 允许偏差毫秒
     * @return 是否新鲜
     */
    public static boolean timestampFresh(String timestamp, long toleranceMs) {
        Long millis = toMillis(timestamp);
        if (millis == null) {
            return false;
        }
        long diff = Math.abs(System.currentTimeMillis() - millis);
        return diff <= Math.max(toleranceMs, 0);
    }

    /**
     * 时间戳转毫秒：小于 1e12 视为秒级
     */
    public static Long toMillis(String timestamp) {
        if (timestamp == null || timestamp.trim().isEmpty()) {
            return null;
        }
        try {
            long value = Long.parseLong(timestamp.trim());
            return value < 1_000_000_000_000L ? value * 1000L : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
