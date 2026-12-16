package com.huake.erp.wh.auth;

import com.huake.erp.wh.config.WhAuthProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Collections;
import java.util.regex.Pattern;

/**
 * 外呼平台会话票据服务
 * <p>
 * 浏览器侧不再保存 ERP 令牌：ERP 入口只带一次性 {@code code}，前端拿 code 换发一个
 * HttpOnly 会话 Cookie（{@code WH_SESSION}），令牌只存在服务端 Redis 里。
 * <ul>
 *     <li>code 一次性：Lua 脚本原子「读取 + 删除」，重复使用直接失败；
 *         （{@code GETDEL} 需要 Redis 6.2+，Lua 方案兼容旧版本且同样原子）</li>
 *     <li>会话票据随机 32 字节，Redis 里映射到 ERP 令牌，过期时间与 ERP 会话同量级；</li>
 *     <li>令牌不出现在 URL、浏览器历史、前端存储与反向代理日志里。</li>
 * </ul>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Component
@Slf4j
public class WhAuthSessionService {

    /** 会话 Cookie 名 */
    public static final String SESSION_COOKIE = "WH_SESSION";

    /** 会话票据在 Redis 中的键前缀 */
    private static final String SESSION_KEY_PREFIX = "wh:auth:session:";

    /** 入口 code 在 Redis 中的键前缀 */
    private static final String CODE_KEY_PREFIX = "wh:auth:entry-code:";

    /** 入口 code 格式：43 位 Base64URL，避免被当成 ERP 令牌直接使用 */
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{32,64}$");

    private static final SecureRandom RANDOM = new SecureRandom();

    /** 原子消费入口 code：GET 后立即 DEL，兼容 Redis 6.2 以下的 GETDEL 缺失 */
    private static final DefaultRedisScript<String> CONSUME_SCRIPT = new DefaultRedisScript<>(
            "local v = redis.call('GET', KEYS[1]) "
                    + "if v then redis.call('DEL', KEYS[1]) end "
                    + "return v",
            String.class);

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private WhAuthProperties whAuthProperties;

    /**
     * 为 ERP 侧签发的令牌生成一次性入口 code
     *
     * @param erpToken ERP 登录令牌
     * @return 一次性 code
     */
    public String createEntryCode(String erpToken) {
        if (erpToken == null || erpToken.trim().isEmpty()) {
            throw new IllegalArgumentException("ERP 令牌不能为空");
        }
        String code = randomToken();
        stringRedisTemplate.opsForValue().set(CODE_KEY_PREFIX + code, erpToken,
                Duration.ofSeconds(Math.max(whAuthProperties.getEntryCodeTtlSeconds(), 10)));
        return code;
    }

    /**
     * 消费一次性入口 code，成功后立即失效
     *
     * @param code 入口 code
     * @return 对应的 ERP 令牌；无效/过期/重复使用返回 null
     */
    public String consumeEntryCode(String code) {
        if (code == null || !CODE_PATTERN.matcher(code.trim()).matches()) {
            return null;
        }
        try {
            String erpToken = stringRedisTemplate.execute(CONSUME_SCRIPT,
                    Collections.singletonList(CODE_KEY_PREFIX + code.trim()));
            if (erpToken == null || erpToken.trim().isEmpty()) {
                return null;
            }
            return erpToken;
        } catch (Exception e) {
            log.warn("消费入口 code 失败：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 用 ERP 令牌换发会话票据
     *
     * @param erpToken ERP 登录令牌
     * @return 会话票据（写入 HttpOnly Cookie）
     */
    public String createSession(String erpToken) {
        String sid = randomToken();
        stringRedisTemplate.opsForValue().set(SESSION_KEY_PREFIX + sid, erpToken,
                Duration.ofSeconds(sessionTtlSeconds()));
        return sid;
    }

    /**
     * 会话票据换回 ERP 令牌
     *
     * @param sid Cookie 里的会话票据
     * @return ERP 令牌；无效/过期返回 null
     */
    public String resolveSession(String sid) {
        if (sid == null || !CODE_PATTERN.matcher(sid.trim()).matches()) {
            return null;
        }
        try {
            String erpToken = stringRedisTemplate.opsForValue().get(SESSION_KEY_PREFIX + sid.trim());
            if (erpToken == null || erpToken.trim().isEmpty()) {
                return null;
            }
            return erpToken;
        } catch (Exception e) {
            // Redis 不可用时按未登录处理，避免拦截器抛出 500 把整站打挂
            log.warn("读取会话票据失败：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 退出登录：删除服务端会话票据
     *
     * @param sid 会话票据
     */
    public void destroySession(String sid) {
        if (sid == null || !CODE_PATTERN.matcher(sid.trim()).matches()) {
            return;
        }
        stringRedisTemplate.delete(SESSION_KEY_PREFIX + sid.trim());
    }

    /**
     * 会话有效期（秒）
     */
    public long sessionTtlSeconds() {
        return Math.max(whAuthProperties.getSessionTtlSeconds(), 60);
    }

    /**
     * 入口 code 有效期（秒）
     */
    public long entryCodeTtlSeconds() {
        return Math.max(whAuthProperties.getEntryCodeTtlSeconds(), 10);
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
