package com.huake.erp.wh.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 挂断参数防篡改：状态白名单 + 服务端计时
 *
 * @author mcf
 */
class WhCallEndGuardTest {

    @Test
    @DisplayName("非法状态直接拒绝，不再落库")
    void rejectsIllegalStatus() {
        assertThrows(IllegalArgumentException.class, () -> WhCallEndGuard.normalizeRequestedStatus("HACKED"));
        assertThrows(IllegalArgumentException.class, () -> WhCallEndGuard.normalizeRequestedStatus("COMPLETED"));
    }

    @Test
    @DisplayName("合法状态归一为大写；未上报返回 null 由服务端推断")
    void normalizesStatus() {
        assertEquals("CONNECTED", WhCallEndGuard.normalizeRequestedStatus(" connected "));
        assertEquals("NO_ANSWER", WhCallEndGuard.normalizeRequestedStatus("no_answer"));
        assertNull(WhCallEndGuard.normalizeRequestedStatus(null));
        assertNull(WhCallEndGuard.normalizeRequestedStatus("  "));
    }

    @Test
    @DisplayName("有时长按接通时间计算，无接通时间回落到发起时间")
    void computesDurationFromServerClock() {
        long now = System.currentTimeMillis();
        Date callTime = new Date(now - 120_000);
        Date answerTime = new Date(now - 60_000);
        Date endTime = new Date(now);

        assertEquals(60, WhCallEndGuard.computeDurationSec(callTime, answerTime, endTime));
        assertEquals(120, WhCallEndGuard.computeDurationSec(callTime, null, endTime));
    }

    @Test
    @DisplayName("时间倒挂返回 0，超长通话封顶 24 小时")
    void clampsDuration() {
        long now = System.currentTimeMillis();
        assertEquals(0, WhCallEndGuard.computeDurationSec(new Date(now), null, new Date(now - 10_000)));
        assertEquals(0, WhCallEndGuard.computeDurationSec(null, null, new Date(now)));

        Date callTime = new Date(now - 3L * 24 * 3600 * 1000);
        assertEquals(24 * 3600, WhCallEndGuard.computeDurationSec(callTime, null, new Date(now)));
    }

    @Test
    @DisplayName("已接通不被降级；已有最终结果优先于客户端上报")
    void mergesStatusWithoutDowngrade() {
        assertEquals("CONNECTED", WhCallEndGuard.mergeStatus("CONNECTED", "NO_ANSWER"));
        assertEquals("NO_ANSWER", WhCallEndGuard.mergeStatus("NO_ANSWER", "CONNECTED"));
        assertEquals("CONNECTED", WhCallEndGuard.mergeStatus("DIALING", "CONNECTED"));
        assertEquals("NO_ANSWER", WhCallEndGuard.mergeStatus("DIALING", null));
        assertEquals("NO_ANSWER", WhCallEndGuard.mergeStatus(null, null));
    }

    @Test
    @DisplayName("接通时间解析：毫秒/秒时间戳与日期串，早于发起时间按发起时间算")
    void parsesAnswerTime() {
        long now = System.currentTimeMillis();
        Date callTime = new Date(now - 120_000);
        long answerMillis = now - 30_000;

        assertEquals(answerMillis, WhCallEndGuard.parseAnswerTime(answerMillis, callTime, new Date(now)).getTime());
        // 10 位秒级时间戳
        assertEquals(answerMillis / 1000 * 1000,
                WhCallEndGuard.parseAnswerTime(answerMillis / 1000, callTime, new Date(now)).getTime());
        // 日期串
        java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        String text = format.format(new Date(answerMillis));
        assertEquals(format.format(new Date(answerMillis)),
                format.format(WhCallEndGuard.parseAnswerTime(text, callTime, new Date(now))));
        // 早于发起时间：夹到发起时间，时长不会被放大
        assertEquals(callTime.getTime(),
                WhCallEndGuard.parseAnswerTime(now - 600_000, callTime, new Date(now)).getTime());
        // 晚于当前时间：夹到当前时间
        assertEquals(now, WhCallEndGuard.parseAnswerTime(now + 600_000, callTime, new Date(now)).getTime());
        // 未上报/非法格式：返回 null，由调用方决定基准
        assertNull(WhCallEndGuard.parseAnswerTime(null, callTime, new Date(now)));
        assertNull(WhCallEndGuard.parseAnswerTime("not-a-time", callTime, new Date(now)));
    }

    @Test
    @DisplayName("已结束的通话按幂等处理")
    void detectsFinished() {
        assertTrue(WhCallEndGuard.finished("CONNECTED", new Date()));
        assertTrue(WhCallEndGuard.finished("NO_ANSWER", new Date()));
        assertFalse(WhCallEndGuard.finished("DIALING", new Date()));
        assertFalse(WhCallEndGuard.finished("CONNECTED", null));
    }
}
