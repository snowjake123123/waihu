package com.huake.erp.wh.auth;

import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.support.WhCallbackSignature;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.time.Duration;

/**
 * 线路平台回调签名校验
 *
 * <p>安全约束：</p>
 * <ol>
 *     <li><b>密钥只读全局配置</b>：{@code wh_config} 中 {@code tenant_id = 0} 的
 *         {@code callback.sign.secret}，租户级同名配置不参与，避免租户伪造其它租户回调；</li>
 *     <li><b>默认强制校验</b>：{@code wh.open.callback.required} 默认 true，未配置密钥时直接拒绝回调，
 *         启动时打印告警；仅显式配置为 false 才允许兼容模式放行；</li>
 *     <li><b>DB 降级</b>：密钥与开关做本地 TTL 缓存，数据库不可用时回退环境变量，避免回调直接 500；</li>
 *     <li><b>重放去重</b>：验签时只检查 nonce 是否已使用，业务成功后才写入 Redis（5 分钟）；
 *         业务失败/409/5xx 不消费 nonce，线路可原样重试。Redis 不可用时降级为仅时间戳窗口校验
 *         并打印告警（多实例场景需依赖 Redis 才能真正防重放）。</li>
 * </ol>
 *
 * @author mcf
 * @since 2026-12-15
 */
@Component
@Slf4j
public class WhCallbackSignatureVerifier {

    /** 时间戳请求头 */
    private static final String HEADER_TIMESTAMP = "X-Wh-Timestamp";

    /** 随机串请求头 */
    private static final String HEADER_NONCE = "X-Wh-Nonce";

    /** 签名请求头 */
    private static final String HEADER_SIGNATURE = "X-Wh-Signature";

    /** DB 故障时配置缓存的有效期，尽快恢复后重新读取 */
    private static final long FAILURE_CACHE_MILLIS = 10_000L;

    @Value("${wh.open.callback.secret:}")
    private String propertySecret;

    /** 默认强制校验：未配置密钥时拒绝回调 */
    @Value("${wh.open.callback.required:true}")
    private String propertyRequired;

    @Value("${wh.open.callback.tolerance-ms:300000}")
    private long propertyToleranceMs;

    /** 密钥/开关本地缓存秒数，避免每次回调都查库 */
    @Value("${wh.open.callback.config-cache-seconds:60}")
    private long configCacheSeconds;

    /** nonce 去重窗口（分钟） */
    @Value("${wh.open.callback.nonce-cache-minutes:5}")
    private long nonceCacheMinutes;

    @Value("${wh.open.callback.nonce-key-prefix:wh:cb:nonce:}")
    private String nonceKeyPrefix;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    private volatile CachedConfig cachedConfig;

    private final Object configLock = new Object();

    /**
     * 校验回调请求
     *
     * @param request 请求
     * @param rawBody 原始请求体
     * @return 校验结果（含建议的 HTTP 状态码）
     */
    public Result verify(HttpServletRequest request, String rawBody) {
        CachedConfig config = currentConfig();
        if (config.getSecret() == null) {
            if (!config.isRequired()) {
                return Result.unconfigured();
            }
            return Result.reject("回调签名密钥未配置，已拒绝本次回调", 503);
        }
        String timestamp = firstNonNull(request.getHeader(HEADER_TIMESTAMP), request.getParameter("timestamp"));
        String nonce = firstNonNull(request.getHeader(HEADER_NONCE), request.getParameter("nonce"));
        String signature = firstNonNull(request.getHeader(HEADER_SIGNATURE), request.getParameter("sign"));
        if (timestamp == null || timestamp.trim().isEmpty()) {
            return Result.reject("缺少回调时间戳", 401);
        }
        if (!WhCallbackSignature.timestampFresh(timestamp, propertyToleranceMs)) {
            return Result.reject("回调时间戳已过期", 401);
        }
        if (!WhCallbackSignature.matches(config.getSecret(), timestamp, nonce, rawBody, signature)) {
            return Result.reject("回调签名校验失败", 401);
        }
        // 只检查 nonce 是否已被使用，不在这里写入：业务成功后再确认，避免 409/5xx 重试被误拒
        if (!hasText(nonce)) {
            log.warn("CDR 回调未携带 nonce，无法做重放去重，仅依赖时间戳窗口");
        } else if (isNonceUsed(nonce)) {
            return Result.reject("重复的回调请求（nonce 已使用）", 401);
        }
        return Result.verified(nonce);
    }

    /**
     * 业务处理成功后确认 nonce，写入 Redis 5 分钟去重窗口。
     * 业务失败/抛异常时不调用，线路可用同一 nonce 原样重试。
     *
     * @param result 验签结果
     */
    public void confirmNonce(Result result) {
        if (result == null || !result.isVerified() || !hasText(result.getNonce())) {
            return;
        }
        String key = nonceKey(result.getNonce());
        try {
            stringRedisTemplate.opsForValue()
                    .setIfAbsent(key, "1", Duration.ofMinutes(Math.max(nonceCacheMinutes, 1)));
        } catch (Exception e) {
            log.warn("Redis nonce 去重不可用，降级为仅时间戳校验：{}", e.getMessage());
        }
    }

    /**
     * nonce 是否已被使用；Redis 不可用时降级放行
     */
    private boolean isNonceUsed(String nonce) {
        try {
            return Boolean.TRUE.equals(stringRedisTemplate.hasKey(nonceKey(nonce)));
        } catch (Exception e) {
            log.warn("Redis nonce 去重不可用，降级为仅时间戳校验：{}", e.getMessage());
            return false;
        }
    }

    private String nonceKey(String nonce) {
        return nonceKeyPrefix + (nonce.length() > 128 ? nonce.substring(0, 128) : nonce);
    }

    /**
     * 读取生效配置：优先全局 DB 配置，DB 异常时回退环境变量
     */
    private CachedConfig currentConfig() {
        CachedConfig cached = cachedConfig;
        long now = System.currentTimeMillis();
        if (cached != null && cached.getExpireAt() > now) {
            return cached;
        }
        synchronized (configLock) {
            cached = cachedConfig;
            if (cached != null && cached.getExpireAt() > now) {
                return cached;
            }
            CachedConfig loaded = loadConfig();
            cachedConfig = loaded;
            return loaded;
        }
    }

    private CachedConfig loadConfig() {
        long now = System.currentTimeMillis();
        try {
            String dbSecret = whPlatformResolver.globalConfig("callback.sign.secret", null);
            String dbRequired = whPlatformResolver.globalConfig("callback.sign.required", null);
            String secret = hasText(dbSecret) ? dbSecret.trim() : trimToNull(propertySecret);
            boolean required = hasText(dbRequired) ? parseBoolean(dbRequired) : parseBoolean(propertyRequired);
            return new CachedConfig(secret, required, now + Math.max(configCacheSeconds, 1) * 1000L);
        } catch (Exception e) {
            log.warn("读取回调签名配置失败，回退环境变量：{}", e.getMessage());
            String secret = trimToNull(propertySecret);
            boolean required = parseBoolean(propertyRequired);
            return new CachedConfig(secret, required, now + FAILURE_CACHE_MILLIS);
        }
    }

    /**
     * 配置保存后主动失效缓存，避免最长 60 秒内仍使用旧密钥
     */
    public void clearCache() {
        synchronized (configLock) {
            cachedConfig = null;
        }
    }

    /**
     * 启动告警：未配置密钥时明确提示回调会被拒绝
     */
    @EventListener(ApplicationReadyEvent.class)
    public void checkSecretOnStartup() {
        CachedConfig config = currentConfig();
        if (config.getSecret() == null) {
            if (config.isRequired()) {
                log.error("CDR 回调签名密钥未配置：所有回调将被拒绝。请配置 wh_config(tenant_id=0) 的 "
                        + "callback.sign.secret 或环境变量 WH_CALLBACK_SECRET");
            } else {
                log.warn("CDR 回调签名密钥未配置且 required=false，回调将按兼容模式放行，存在伪造风险");
            }
        } else {
            log.info("CDR 回调签名校验已启用（required={}）", config.isRequired());
        }
    }

    /**
     * 校验结果
     */
    @Getter
    public static final class Result {

        /** 是否允许继续处理 */
        private final boolean accepted;

        /** 是否完成了签名校验 */
        private final boolean verified;

        /** 拒绝原因 */
        private final String message;

        /** 建议返回的 HTTP 状态码，便于线路侧按语义重试 */
        private final int httpStatus;

        /** 本次请求的 nonce，业务成功后用于确认消费 */
        private final String nonce;

        private Result(boolean accepted, boolean verified, String message, int httpStatus, String nonce) {
            this.accepted = accepted;
            this.verified = verified;
            this.message = message;
            this.httpStatus = httpStatus;
            this.nonce = nonce;
        }

        static Result verified(String nonce) {
            return new Result(true, true, "签名校验通过", 200, nonce);
        }

        static Result unconfigured() {
            return new Result(true, false, "未配置回调签名密钥，按兼容模式放行", 200, null);
        }

        static Result reject(String message, int httpStatus) {
            return new Result(false, false, message, httpStatus, null);
        }
    }

    /**
     * 带过期时间的配置快照
     */
    @Getter
    private static final class CachedConfig {

        private final String secret;

        private final boolean required;

        private final long expireAt;

        private CachedConfig(String secret, boolean required, long expireAt) {
            this.secret = secret;
            this.required = required;
            this.expireAt = expireAt;
        }
    }

    private String firstNonNull(String first, String second) {
        return first != null && !first.trim().isEmpty() ? first : second;
    }

    private boolean parseBoolean(String value) {
        return value != null && ("true".equalsIgnoreCase(value.trim()) || "1".equals(value.trim()));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
