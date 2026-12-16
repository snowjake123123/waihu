package com.huake.erp.wh.support;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Set;

/**
 * 通话结束参数校验与时长计算
 * <p>
 * 挂断接口不再采信客户端上报的 {@code durationSec}：时长一律按服务端记录的发起点
 * {@code call_time}（有接通时间 {@code answer_time} 时优先用它）到本次请求到达时间计算，
 * 客户端只能上报状态，且状态必须落在合法集合内。
 *
 * @author mcf
 * @since 2026-12-16
 */
public final class WhCallEndGuard {

    /** 已接通 */
    public static final String CONNECTED = "CONNECTED";

    /** 未接通 */
    public static final String NO_ANSWER = "NO_ANSWER";

    /** 占线 */
    public static final String BUSY = "BUSY";

    /** 呼叫失败 / 空号 */
    public static final String INVALID = "INVALID";

    /** 客户端允许上报的状态 */
    private static final Set<String> CLIENT_STATUSES = Set.of(CONNECTED, NO_ANSWER, BUSY, INVALID);

    /** 已产生最终结果的状态 */
    public static final Set<String> FINAL_STATUSES = Set.of(CONNECTED, NO_ANSWER, BUSY, INVALID);

    /** 单通电话最大计时上限（秒）：24 小时，防止异常时间戳造成天价话单 */
    private static final int MAX_DURATION_SEC = 24 * 3600;

    private WhCallEndGuard() {
    }

    /**
     * 校验并归一客户端上报的状态
     *
     * @param raw 客户端状态
     * @return 标准状态；未上报返回 null（由服务端按已有结果推断）
     * @throws IllegalArgumentException 状态不在合法集合内
     */
    public static String normalizeRequestedStatus(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String status = raw.trim().toUpperCase(Locale.ROOT);
        if (!CLIENT_STATUSES.contains(status)) {
            throw new IllegalArgumentException("非法通话状态：" + raw);
        }
        return status;
    }

    /**
     * 解析客户端上报的接通时刻
     *
     * <p>支持毫秒时间戳、秒时间戳、{@code yyyy-MM-dd HH:mm:ss}（可带毫秒）与 ISO-8601（T 分隔、Z 结尾）。
     * 解析结果夹在 {@code [callTime, now]} 区间内：早于发起时间按发起时间算，晚于当前时间按当前时间算，
     * 保证客户端无法用接通时间把时长做大。</p>
     *
     * @param raw      客户端上报值，可为空
     * @param callTime 通话发起时间
     * @param now      服务端当前时间
     * @return 归一后的接通时间；未上报/格式非法返回 null
     */
    public static Date parseAnswerTime(Object raw, Date callTime, Date now) {
        if (raw == null) {
            return null;
        }
        String text = raw.toString().trim();
        if (text.isEmpty()) {
            return null;
        }
        Date parsed = parseTimestamp(text);
        if (parsed == null) {
            return null;
        }
        if (callTime != null && parsed.before(callTime)) {
            parsed = callTime;
        }
        if (now != null && parsed.after(now)) {
            parsed = now;
        }
        return parsed;
    }

    private static Date parseTimestamp(String text) {
        try {
            long value = Long.parseLong(text);
            // 10 位按秒、13 位按毫秒，避免把秒级时间戳当成 1970 年
            return value < 100_000_000_000L ? new Date(value * 1000L) : new Date(value);
        } catch (NumberFormatException ignored) {
            // 继续按日期字符串解析
        }
        String normalized = text.replace('T', ' ').replace("Z", "").trim();
        int dot = normalized.indexOf('.');
        if (dot > 0) {
            normalized = normalized.substring(0, dot);
        }
        String[] patterns = {"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy/MM/dd HH:mm:ss"};
        for (String pattern : patterns) {
            SimpleDateFormat format = new SimpleDateFormat(pattern);
            format.setLenient(false);
            try {
                return format.parse(normalized);
            } catch (Exception ignored) {
                // 尝试下一个格式
            }
        }
        return null;
    }

    /**
     * 服务端计时：结束时间 - (接通时间优先，否则发起时间)
     *
     * @param callTime   发起时间
     * @param answerTime 接通时间，可为空
     * @param endTime    结束时间
     * @return 时长（秒），异常/倒挂时间为 0，上限 24 小时
     */
    public static int computeDurationSec(Date callTime, Date answerTime, Date endTime) {
        Date base = answerTime != null ? answerTime : callTime;
        if (base == null || endTime == null) {
            return 0;
        }
        long diff = (endTime.getTime() - base.getTime()) / 1000L;
        if (diff <= 0) {
            return 0;
        }
        return (int) Math.min(diff, MAX_DURATION_SEC);
    }

    /**
     * 状态合并：已接通不被降级；历史最终状态优先于客户端上报
     *
     * @param currentStatus   库里状态
     * @param requestedStatus 客户端上报状态
     * @return 合并后的状态
     */
    public static String mergeStatus(String currentStatus, String requestedStatus) {
        String current = currentStatus == null ? null : currentStatus.trim().toUpperCase(Locale.ROOT);
        if (CONNECTED.equals(current)) {
            return CONNECTED;
        }
        if (current != null && FINAL_STATUSES.contains(current)) {
            return current;
        }
        return requestedStatus == null ? NO_ANSWER : requestedStatus;
    }

    /**
     * 是否已经结束（重复挂断按幂等处理，不再重算时长与费用）
     *
     * @param status   库里状态
     * @param endTime  结束时间
     * @return true=已结束
     */
    public static boolean finished(String status, Date endTime) {
        return endTime != null && status != null && FINAL_STATUSES.contains(status.toUpperCase(Locale.ROOT));
    }
}
