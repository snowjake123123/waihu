package com.huake.erp.wh.support;

import com.huake.erp.wh.platform.WhPlatformResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import javax.annotation.Resource;

/**
 * ERP 档案写回客户端。
 *
 * <p>仅写白名单字段（跟进方式/时间/结果/小结文本/下次跟进/可选录音），
 * 绝不写回金额、线路与内部评分。返回码约定：200 成功、409 已存在视为成功、
 * 4xx 参数错误不可重试、5xx 可重试。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Component
public class WhErpWritebackClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhErpWritebackClient.class);

    @Value("${wh.erp.base-url:}")
    private String erpBaseUrl;

    @Resource
    @Qualifier("whRestTemplate")
    private RestTemplate whRestTemplate;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    /**
     * 自动写回开关（默认关闭），且必须配置 ERP 接口地址。
     */
    public boolean enabled() {
        if (!StringUtils.hasText(erpBaseUrl)) {
            return false;
        }
        return "true".equalsIgnoreCase(whPlatformResolver.config("postcall.erpWriteback.enabled", "false"));
    }

    /**
     * 推送到 ERP 写回接口。
     *
     * @param idemKey     幂等键，透传到 ERP 侧
     * @param payloadJson 白名单字段 JSON
     * @return 推送结果，不抛异常
     */
    public PushResult push(String idemKey, String payloadJson) {
        String base = erpBaseUrl.endsWith("/") ? erpBaseUrl.substring(0, erpBaseUrl.length() - 1) : erpBaseUrl;
        String url = base + "/wh/writeback/follow";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Idempotency-Key", idemKey == null ? "" : idemKey);
        String token = whPlatformResolver.config("postcall.erp.token", "");
        if (StringUtils.hasText(token)) {
            headers.set(HttpHeaders.AUTHORIZATION, token);
        }
        try {
            ResponseEntity<String> response = whRestTemplate.postForEntity(url,
                    new HttpEntity<>(payloadJson, headers), String.class);
            HttpStatus status = response.getStatusCode();
            if (status == HttpStatus.CONFLICT) {
                // 409：ERP 侧已存在同一条跟进记录，按幂等语义视为成功
                return PushResult.ok(status.value(), "ERP 返回 409，已存在同一条跟进，视为成功");
            }
            if (response.getStatusCode().is2xxSuccessful()) {
                return PushResult.ok(status.value(), response.getBody());
            }
            return new PushResult(false, status.is5xxServerError(), status.value(),
                    "ERP 返回 " + status.value());
        } catch (HttpStatusCodeException e) {
            int code = e.getRawStatusCode();
            if (code == HttpStatus.CONFLICT.value()) {
                return PushResult.ok(code, "ERP 返回 409，已存在同一条跟进，视为成功");
            }
            boolean retryable = code >= 500;
            return new PushResult(false, retryable, code, "ERP 返回 " + code + "：" + brief(e.getResponseBodyAsString()));
        } catch (Exception e) {
            // 超时/连接失败属于可重试
            LOGGER.warn("ERP 写回调用异常：{}", e.getMessage());
            return new PushResult(false, true, null, "ERP 调用异常：" + brief(e.getMessage()));
        }
    }

    private String brief(String message) {
        if (message == null) {
            return "";
        }
        return message.length() > 400 ? message.substring(0, 400) : message;
    }

    /**
     * 写回结果。
     */
    public static class PushResult {
        private final boolean success;
        private final boolean retryable;
        private final Integer code;
        private final String message;

        public PushResult(boolean success, boolean retryable, Integer code, String message) {
            this.success = success;
            this.retryable = retryable;
            this.code = code;
            this.message = message;
        }

        public static PushResult ok(Integer code, String message) {
            return new PushResult(true, false, code, message);
        }

        public boolean isSuccess() {
            return success;
        }

        public boolean isRetryable() {
            return retryable;
        }

        public Integer getCode() {
            return code;
        }

        public String getMessage() {
            return message;
        }
    }
}
