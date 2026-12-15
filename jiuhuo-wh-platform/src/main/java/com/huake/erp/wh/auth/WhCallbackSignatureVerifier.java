package com.huake.erp.wh.auth;

import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.support.WhCallbackSignature;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

/**
 * 线路平台回调签名校验
 *
 * <p>密钥读取顺序：{@code wh_config} 的 {@code callback.sign.secret}（全局配置）→
 * 配置文件 {@code wh.open.callback.secret}（可来自环境变量 WH_CALLBACK_SECRET）。
 * 未配置密钥时默认放行并打印告警，保证存量线路升级后仍可回调；
 * 生产环境可把 {@code callback.sign.required} 置为 true，强制拒绝无签名回调。</p>
 *
 * @author mcf
 * @since 2026-12-15
 */
@Component
public class WhCallbackSignatureVerifier {

    /** 时间戳请求头 */
    private static final String HEADER_TIMESTAMP = "X-Wh-Timestamp";

    /** 随机串请求头 */
    private static final String HEADER_NONCE = "X-Wh-Nonce";

    /** 签名请求头 */
    private static final String HEADER_SIGNATURE = "X-Wh-Signature";

    @Value("${wh.open.callback.secret:}")
    private String propertySecret;

    @Value("${wh.open.callback.required:false}")
    private String propertyRequired;

    @Value("${wh.open.callback.tolerance-ms:300000}")
    private long propertyToleranceMs;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    /**
     * 校验回调请求
     *
     * @param request 请求
     * @param rawBody 原始请求体
     * @return 校验结果
     */
    public Result verify(HttpServletRequest request, String rawBody) {
        String secret = trimToNull(whPlatformResolver.config("callback.sign.secret", propertySecret));
        boolean required = parseBoolean(whPlatformResolver.config("callback.sign.required", propertyRequired));
        if (secret == null) {
            if (required) {
                return Result.reject("回调签名密钥未配置，已拒绝本次回调");
            }
            return Result.unconfigured();
        }
        String timestamp = firstNonNull(request.getHeader(HEADER_TIMESTAMP), request.getParameter("timestamp"));
        String nonce = firstNonNull(request.getHeader(HEADER_NONCE), request.getParameter("nonce"));
        String signature = firstNonNull(request.getHeader(HEADER_SIGNATURE), request.getParameter("sign"));
        if (timestamp == null || timestamp.trim().isEmpty()) {
            return Result.reject("缺少回调时间戳");
        }
        if (!WhCallbackSignature.timestampFresh(timestamp, propertyToleranceMs)) {
            return Result.reject("回调时间戳已过期");
        }
        if (!WhCallbackSignature.matches(secret, timestamp, nonce, rawBody, signature)) {
            return Result.reject("回调签名校验失败");
        }
        return Result.verified();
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

        private Result(boolean accepted, boolean verified, String message) {
            this.accepted = accepted;
            this.verified = verified;
            this.message = message;
        }

        static Result verified() {
            return new Result(true, true, "签名校验通过");
        }

        static Result unconfigured() {
            return new Result(true, false, "未配置回调签名密钥，按兼容模式放行");
        }

        static Result reject(String message) {
            return new Result(false, false, message);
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
}
