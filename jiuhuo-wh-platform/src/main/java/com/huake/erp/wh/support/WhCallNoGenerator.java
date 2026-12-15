package com.huake.erp.wh.support;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 通话编号生成器
 *
 * <p>历史实现用「秒级时间戳 + 3 位随机数」，同一秒并发外呼时只有 1000 个取值，
 * 碰撞后直接撞 {@code uk_call_no} 唯一键报错。现改为毫秒时间戳 + 6 位 36 进制随机串，
 * 长度 25 位（列宽 32 位），单毫秒内可容纳约 21 亿种组合，并由调用方对极少数冲突做重试。</p>
 *
 * @author mcf
 * @since 2026-12-15
 */
@Component
public class WhCallNoGenerator {

    private static final String PREFIX = "WH";

    private static final DateTimeFormatter TIMESTAMP_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private static final char[] ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray();

    private static final int RANDOM_LENGTH = 6;

    private final SecureRandom random = new SecureRandom();

    /**
     * 生成下一个通话编号
     *
     * @return 形如 WH20261215193012345A1B2C
     */
    public String next() {
        StringBuilder sb = new StringBuilder(2 + 17 + RANDOM_LENGTH);
        sb.append(PREFIX).append(TIMESTAMP_FORMATTER.format(LocalDateTime.now()));
        for (int i = 0; i < RANDOM_LENGTH; i++) {
            sb.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        }
        return sb.toString();
    }
}
