package com.huake.erp.wh.auth;

import com.huake.erp.wh.config.WhAuthProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会话票据服务：一次性 code 原子消费、会话换发与销毁
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhAuthSessionServiceTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private WhAuthProperties whAuthProperties;

    @InjectMocks
    private WhAuthSessionService whAuthSessionService;

    @BeforeEach
    void setUp() {
        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(whAuthProperties.getEntryCodeTtlSeconds()).thenReturn(60L);
        lenient().when(whAuthProperties.getSessionTtlSeconds()).thenReturn(28800L);
    }

    @Test
    @DisplayName("入口 code 一次性：第一次换回令牌，第二次为空（Lua 原子消费）")
    void entryCodeIsSingleUse() {
        when(stringRedisTemplate.execute(any(DefaultRedisScript.class), anyList()))
                .thenReturn("erp-token", (String) null);

        String code = whAuthSessionService.createEntryCode("erp-token");
        assertTrue(code.matches("^[A-Za-z0-9_-]{32,64}$"));
        assertNotEquals("erp-token", code);
        // 保留 TTL：写入 code 时必须带过期时间
        verify(valueOperations).set(eq("wh:auth:entry-code:" + code), eq("erp-token"), any(Duration.class));

        assertEquals("erp-token", whAuthSessionService.consumeEntryCode(code));
        assertNull(whAuthSessionService.consumeEntryCode(code), "重复使用必须失败");
        verify(stringRedisTemplate, times(2)).execute(any(DefaultRedisScript.class), anyList());
    }

    @Test
    @DisplayName("非法格式的 code 不查 Redis，直接拒绝")
    void rejectsMalformedCode() {
        assertNull(whAuthSessionService.consumeEntryCode(null));
        assertNull(whAuthSessionService.consumeEntryCode("short"));
        assertNull(whAuthSessionService.consumeEntryCode("bad code with space 1234567890123456789012345"));
    }

    @Test
    @DisplayName("会话换发：Redis 里只存随机票据到 ERP 令牌的映射")
    void createsAndResolvesSession() {
        when(valueOperations.get(anyString())).thenReturn("erp-token");

        String sid = whAuthSessionService.createSession("erp-token");
        assertTrue(sid.matches("^[A-Za-z0-9_-]{32,64}$"));
        verify(valueOperations).set(eq("wh:auth:session:" + sid), eq("erp-token"), any(Duration.class));

        assertEquals("erp-token", whAuthSessionService.resolveSession(sid));
        assertNull(whAuthSessionService.resolveSession("not-a-session"));
    }

    @Test
    @DisplayName("Redis 故障时按未登录处理，不把异常抛给拦截器")
    void redisFailureDegradesToUnauthenticated() {
        when(stringRedisTemplate.execute(any(DefaultRedisScript.class), anyList()))
                .thenThrow(new RuntimeException("redis down"));
        assertNull(whAuthSessionService.consumeEntryCode("a".repeat(43)));

        when(valueOperations.get(anyString())).thenThrow(new RuntimeException("redis down"));
        assertNull(whAuthSessionService.resolveSession("b".repeat(43)));
    }

    @Test
    @DisplayName("退出登录删除服务端票据")
    void destroysSession() {
        String sid = whAuthSessionService.createSession("erp-token");
        whAuthSessionService.destroySession(sid);
        verify(stringRedisTemplate).delete("wh:auth:session:" + sid);
        assertFalse(sid.isEmpty());
    }
}
