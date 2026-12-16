package com.huake.erp.wh.auth;

import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.support.WhCallbackSignature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 回调签名校验回归测试：全局密钥、默认强制、DB 降级、nonce 去重
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhCallbackSignatureVerifierTest {

    private static final String BODY = "{\"callNo\":\"WH20261216TEST\",\"duration\":30}";

    @Mock
    private WhPlatformResolver whPlatformResolver;

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private WhCallbackSignatureVerifier verifier;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(verifier, "propertySecret", "");
        ReflectionTestUtils.setField(verifier, "propertyRequired", "true");
        ReflectionTestUtils.setField(verifier, "propertyToleranceMs", 300_000L);
        ReflectionTestUtils.setField(verifier, "configCacheSeconds", 60L);
        ReflectionTestUtils.setField(verifier, "nonceCacheMinutes", 5L);
        ReflectionTestUtils.setField(verifier, "nonceKeyPrefix", "wh:cb:nonce:");
    }

    @Test
    @DisplayName("默认强制校验：无密钥时拒绝回调（503）")
    void missingSecretRejectsByDefault() {
        when(whPlatformResolver.globalConfig(anyString(), any())).thenThrow(new RuntimeException("db down"));

        WhCallbackSignatureVerifier.Result result = verifier.verify(request(null, null, null), BODY);

        assertFalse(result.isAccepted());
        assertEquals(503, result.getHttpStatus());
    }

    @Test
    @DisplayName("密钥只读全局配置，不读取租户级 config")
    void secretIsLoadedFromGlobalConfigOnly() {
        ReflectionTestUtils.setField(verifier, "propertySecret", "env-secret");
        when(whPlatformResolver.globalConfig(eq("callback.sign.secret"), any())).thenReturn("global-secret");
        when(whPlatformResolver.globalConfig(eq("callback.sign.required"), any())).thenReturn("true");
        when(stringRedisTemplate.hasKey(anyString())).thenReturn(false);

        String timestamp = String.valueOf(System.currentTimeMillis());
        String signature = WhCallbackSignature.sign("global-secret", timestamp, "nonce-1", BODY);
        WhCallbackSignatureVerifier.Result result =
                verifier.verify(request(timestamp, "nonce-1", signature), BODY);

        assertTrue(result.isAccepted());
        assertTrue(result.isVerified());
        verify(whPlatformResolver).globalConfig("callback.sign.secret", null);
        verify(whPlatformResolver, never()).config(anyString(), anyString());
    }

    @Test
    @DisplayName("DB 不可用时回退环境变量密钥")
    void dbFailureFallsBackToEnvironmentSecret() {
        ReflectionTestUtils.setField(verifier, "propertySecret", "env-secret");
        when(whPlatformResolver.globalConfig(anyString(), any())).thenThrow(new RuntimeException("db down"));
        when(stringRedisTemplate.hasKey(anyString())).thenReturn(false);

        String timestamp = String.valueOf(System.currentTimeMillis());
        String signature = WhCallbackSignature.sign("env-secret", timestamp, "nonce-2", BODY);
        WhCallbackSignatureVerifier.Result result =
                verifier.verify(request(timestamp, "nonce-2", signature), BODY);

        assertTrue(result.isAccepted());
        assertTrue(result.isVerified());
    }

    @Test
    @DisplayName("验签阶段只检查不消费 nonce，业务成功后 confirm 才写入")
    void nonceIsConsumedOnlyAfterBusinessSuccess() {
        ReflectionTestUtils.setField(verifier, "propertySecret", "env-secret");
        when(whPlatformResolver.globalConfig(anyString(), any())).thenThrow(new RuntimeException("db down"));
        when(stringRedisTemplate.hasKey(anyString())).thenReturn(false);
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);

        String timestamp = String.valueOf(System.currentTimeMillis());
        String signature = WhCallbackSignature.sign("env-secret", timestamp, "nonce-later", BODY);
        WhCallbackSignatureVerifier.Result result =
                verifier.verify(request(timestamp, "nonce-later", signature), BODY);
        assertTrue(result.isAccepted());
        // 业务未成功前不写 Redis，保证 409/5xx 可用同一 nonce 重试
        org.mockito.Mockito.verify(stringRedisTemplate, never()).opsForValue();

        verifier.confirmNonce(result);
        org.mockito.Mockito.verify(valueOperations).setIfAbsent(eq("wh:cb:nonce:nonce-later"), eq("1"), any());
    }

    @Test
    @DisplayName("重复 nonce 被拒绝")
    void duplicateNonceIsRejected() {
        ReflectionTestUtils.setField(verifier, "propertySecret", "env-secret");
        when(whPlatformResolver.globalConfig(anyString(), any())).thenThrow(new RuntimeException("db down"));
        when(stringRedisTemplate.hasKey(anyString())).thenReturn(true);

        String timestamp = String.valueOf(System.currentTimeMillis());
        String signature = WhCallbackSignature.sign("env-secret", timestamp, "nonce-dup", BODY);
        WhCallbackSignatureVerifier.Result result =
                verifier.verify(request(timestamp, "nonce-dup", signature), BODY);

        assertFalse(result.isAccepted());
        assertEquals(401, result.getHttpStatus());
    }

    @Test
    @DisplayName("Redis 不可用时降级为仅时间戳校验")
    void redisFailureDegradesGracefully() {
        ReflectionTestUtils.setField(verifier, "propertySecret", "env-secret");
        when(whPlatformResolver.globalConfig(anyString(), any())).thenThrow(new RuntimeException("db down"));
        when(stringRedisTemplate.hasKey(anyString())).thenThrow(new RuntimeException("redis down"));

        String timestamp = String.valueOf(System.currentTimeMillis());
        String signature = WhCallbackSignature.sign("env-secret", timestamp, "nonce-3", BODY);
        WhCallbackSignatureVerifier.Result result =
                verifier.verify(request(timestamp, "nonce-3", signature), BODY);

        assertTrue(result.isAccepted());
        assertTrue(result.isVerified());
    }

    private MockHttpServletRequest request(String timestamp, String nonce, String signature) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (timestamp != null) {
            request.addHeader("X-Wh-Timestamp", timestamp);
        }
        if (nonce != null) {
            request.addHeader("X-Wh-Nonce", nonce);
        }
        if (signature != null) {
            request.addHeader("X-Wh-Signature", signature);
        }
        return request;
    }
}
