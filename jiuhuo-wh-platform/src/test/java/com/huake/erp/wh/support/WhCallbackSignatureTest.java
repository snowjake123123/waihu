package com.huake.erp.wh.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 回调签名回归测试
 *
 * @author mcf
 */
class WhCallbackSignatureTest {

    private static final String SECRET = "unit-test-secret";

    @Test
    @DisplayName("签名可复算，篡改报文或时间戳后校验失败")
    void signatureMatchesOnlyOriginalPayload() {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String nonce = "n-1";
        String body = "{\"callNo\":\"WH20261215ABC\",\"duration\":30}";
        String signature = WhCallbackSignature.sign(SECRET, timestamp, nonce, body);

        assertNotNull(signature);
        assertTrue(WhCallbackSignature.matches(SECRET, timestamp, nonce, body, signature));
        assertFalse(WhCallbackSignature.matches(SECRET, timestamp, nonce, body + " ", signature));
        assertFalse(WhCallbackSignature.matches("other-secret", timestamp, nonce, body, signature));
        assertFalse(WhCallbackSignature.matches(SECRET, timestamp, "n-2", body, signature));
    }

    @Test
    @DisplayName("时间戳窗口同时兼容秒级与毫秒级")
    void timestampWindowAcceptsSecondsAndMillis() {
        long now = System.currentTimeMillis();
        assertTrue(WhCallbackSignature.timestampFresh(String.valueOf(now), 300_000L));
        assertTrue(WhCallbackSignature.timestampFresh(String.valueOf(now / 1000), 300_000L));
        assertFalse(WhCallbackSignature.timestampFresh(String.valueOf(now - 600_000L), 300_000L));
        assertFalse(WhCallbackSignature.timestampFresh("not-a-number", 300_000L));
    }
}
