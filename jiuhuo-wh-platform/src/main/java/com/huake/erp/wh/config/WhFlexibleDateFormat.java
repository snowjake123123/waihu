package com.huake.erp.wh.config;

import java.text.DateFormat;
import java.text.FieldPosition;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.Date;
import java.util.GregorianCalendar;

/**
 * 外呼平台日期格式适配
 * <p>
 * 输出统一为 yyyy-MM-dd HH:mm:ss；输入同时兼容业务格式与浏览器
 * {@code JSON.stringify(new Date())} 产生的 ISO8601（2026-11-19T16:00:00.000Z）。
 *
 * @author mcf
 * @since 2026-11-20
 */
public class WhFlexibleDateFormat extends DateFormat {

    private static final long serialVersionUID = 6713242456058732162L;

    private static final String PATTERN = "yyyy-MM-dd HH:mm:ss";

    /**
     * 业务格式所在位置：ISO8601 的日期与时间之间用 T 分隔
     */
    private static final int ISO_TIME_SEPARATOR_INDEX = 10;

    private static final ThreadLocal<SimpleDateFormat> LOCAL_FORMAT = ThreadLocal.withInitial(() -> {
        SimpleDateFormat format = new SimpleDateFormat(PATTERN);
        format.setLenient(false);
        return format;
    });

    /**
     * 补齐 DateFormat 基类的 calendar 字段
     * 否则 Spring Boot 在设置时区时会因 calendar 为 null 抛空指针
     */
    public WhFlexibleDateFormat() {
        super();
        setCalendar(new GregorianCalendar());
    }

    @Override
    public StringBuffer format(Date date, StringBuffer toAppendTo, FieldPosition fieldPosition) {
        toAppendTo.append(LOCAL_FORMAT.get().format(date));
        return toAppendTo;
    }

    @Override
    public Date parse(String source, ParsePosition pos) {
        pos.setIndex(0);
        pos.setErrorIndex(-1);
        if (source == null) {
            return null;
        }
        Date parsed = LOCAL_FORMAT.get().parse(source, pos);
        if (parsed != null && pos.getIndex() == source.length()) {
            return parsed;
        }
        pos.setIndex(0);
        pos.setErrorIndex(-1);
        if (source.length() > ISO_TIME_SEPARATOR_INDEX
                && (source.charAt(ISO_TIME_SEPARATOR_INDEX) == 'T' || source.charAt(ISO_TIME_SEPARATOR_INDEX) == 't')) {
            try {
                Date isoDate = Date.from(Instant.parse(source));
                pos.setIndex(source.length());
                return isoDate;
            } catch (Exception e) {
                pos.setErrorIndex(0);
                return null;
            }
        }
        pos.setErrorIndex(0);
        return null;
    }

    @Override
    public Object clone() {
        return new WhFlexibleDateFormat();
    }
}
