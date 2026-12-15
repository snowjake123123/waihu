package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhCallTaskCustomer;
import com.huake.erp.wh.entity.WhTranscript;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhBillingService;
import com.huake.erp.wh.service.WhCallCdrService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 线路平台 CDR 回调处理实现
 *
 * <p>关键约束：</p>
 * <ol>
 *     <li>回调没有登录态，定位记录时临时忽略租户过滤，定位成功后立刻绑定该记录的
 *         {@code tenant_id}，后续查询/写入都由租户插件按绑定租户收敛；</li>
 *     <li>重复回调不重复计费、不覆盖已有录音地址；录音地址只允许由空补齐，不允许被空值覆盖；</li>
 *     <li>通话状态合并采用「接通优先」策略，避免乱序回调把已接通记录改回未接通。</li>
 * </ol>
 *
 * @author mcf
 * @since 2026-12-15
 */
@Service
@Slf4j
public class WhCallCdrServiceImpl implements WhCallCdrService {

    private static final String STATUS_DIALING = "DIALING";

    private static final String STATUS_CONNECTED = "CONNECTED";

    private static final String STATUS_NO_ANSWER = "NO_ANSWER";

    private static final String STATUS_BUSY = "BUSY";

    private static final String STATUS_INVALID = "INVALID";

    /** 已产生最终结果的通话状态 */
    private static final Set<String> FINAL_STATUSES = Set.of(STATUS_CONNECTED, STATUS_NO_ANSWER, STATUS_BUSY, STATUS_INVALID);

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhTranscriptMapper whTranscriptMapper;

    @Resource
    private WhCallTaskCustomerMapper whCallTaskCustomerMapper;

    @Resource
    private WhBillingService whBillingService;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    @Override
    public Map<String, Object> handleCallback(Map<String, Object> body) {
        if (body == null || body.isEmpty()) {
            throw new IllegalArgumentException("回调报文不能为空");
        }
        WhCallRecord record = locateRecord(body);
        if (record == null) {
            throw new IllegalArgumentException("无法匹配通话记录");
        }
        Long tenantId = record.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("通话记录缺少租户信息，已拒绝本次回调");
        }
        // 回调无登录态：显式绑定记录所属租户/组织，后续读写都限定在该租户内
        WhPlatformResolver.bind(tenantId, record.getCallerOrgId());
        try {
            return apply(record, body, tenantId);
        } finally {
            WhPlatformResolver.clear();
        }
    }

    /**
     * 定位通话记录：callId → callNo → platformCallId。
     * 该阶段没有登录态也没有租户信息，只能临时忽略租户过滤做全局查找，查完立即还原。
     */
    private WhCallRecord locateRecord(Map<String, Object> body) {
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        TenantIgnoreContext.setIgnore(true);
        try {
            Long callId = toLong(body.get("callId"));
            if (callId != null) {
                WhCallRecord record = whCallRecordMapper.selectById(callId);
                if (record != null) {
                    return record;
                }
            }
            String callNo = trimToNull(text(body.get("callNo")));
            if (callNo != null) {
                LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
                wrapper.eq(WhCallRecord::getCallNo, callNo).orderByDesc(WhCallRecord::getId).last("limit 1");
                WhCallRecord record = whCallRecordMapper.selectOne(wrapper);
                if (record != null) {
                    return record;
                }
            }
            String platformCallId = trimToNull(text(body.get("platformCallId")));
            if (platformCallId != null) {
                LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
                wrapper.eq(WhCallRecord::getPlatformCallId, platformCallId)
                        .orderByDesc(WhCallRecord::getId)
                        .last("limit 1");
                return whCallRecordMapper.selectOne(wrapper);
            }
            return null;
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
            if (!ignoredBefore) {
                TenantIgnoreContext.clear();
            }
        }
    }

    private Map<String, Object> apply(WhCallRecord record, Map<String, Object> body, Long tenantId) {
        int incomingDuration = parseDuration(body);
        String incomingStatus = normalizeStatus(text(body.get("status")), incomingDuration);
        String recordingUrl = trimToNull(text(body.get("recordingUrl")));

        int currentDuration = record.getDurationSec() == null ? 0 : record.getDurationSec();
        String currentStatus = record.getStatus();
        boolean finished = isFinal(currentStatus) && record.getCallEndTime() != null;
        boolean recordingCovered = recordingUrl == null || hasText(record.getRecordingUrl());
        // 幂等：已结束且本次没有新时长、没有新录音，视为平台重复投递，直接返回
        if (finished && incomingDuration <= currentDuration && recordingCovered) {
            log.info("CDR 重复回调已忽略：callNo={}, callId={}", record.getCallNo(), record.getId());
            return result(record, true, "重复回调，已忽略");
        }

        record.setDurationSec(Math.max(currentDuration, incomingDuration));
        record.setStatus(mergeStatus(currentStatus, incomingStatus));
        if (record.getCallEndTime() == null) {
            record.setCallEndTime(new Date());
        }
        // 空值保护：只有平台明确回传了非空录音地址才覆盖，避免把已有录音清空
        if (recordingUrl != null) {
            record.setRecordingUrl(recordingUrl);
        }
        if (hasText(record.getRecordingUrl())) {
            record.setRecordingExpire(plusMonths(new Date(), retentionMonths(record)));
        }

        boolean finalStatus = isFinal(record.getStatus());
        if (finalStatus || incomingDuration > 0) {
            try {
                BigDecimal fee = whBillingService.charge(record, record.getDurationSec(), tenantId, record.getCallerOrgId());
                if (fee != null) {
                    record.setFee(fee);
                }
            } catch (DuplicateKeyException e) {
                // 并发回调时用量唯一键冲突，说明已由另一条回调完成计费，不重复计费
                log.warn("CDR 并发回调计费冲突，按已计费处理：callId={}", record.getId());
            }
        }
        whCallRecordMapper.updateById(record);

        if (finalStatus || hasText(record.getRecordingUrl())) {
            ensureTranscript(record, tenantId);
        }
        syncTaskCustomer(record);
        return result(record, false, "接收成功");
    }

    /**
     * 生成/保留转写占位记录，显式带租户 id（回调无登录态，自动填充拿不到租户）
     */
    private void ensureTranscript(WhCallRecord record, Long tenantId) {
        LambdaQueryWrapper<WhTranscript> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhTranscript::getCallRecordId, record.getId())
                .eq(WhTranscript::getDeleteFlag, 0)
                .last("limit 1");
        WhTranscript transcript = whTranscriptMapper.selectOne(wrapper);
        if (transcript != null) {
            return;
        }
        transcript = new WhTranscript();
        transcript.setCallRecordId(record.getId());
        transcript.setTenantId(tenantId);
        transcript.setStatus("PENDING");
        transcript.setRetryCount(0);
        transcript.setLastError("");
        transcript.setDeleteFlag(0);
        transcript.setCreateTime(new Date());
        transcript.setUpdateTime(new Date());
        try {
            whTranscriptMapper.insert(transcript);
        } catch (DuplicateKeyException e) {
            // 并发回调下另一条已插入占位记录，忽略即可
            log.info("CDR 并发回调转写占位已存在：callId={}", record.getId());
        }
    }

    /**
     * 同步外呼任务名单的拨打状态，避免回调完成后名单仍停在「回拨中」。
     * 用列名构造 UpdateWrapper，不做实体元数据解析，纯单元测试环境也能直接跑通。
     */
    private void syncTaskCustomer(WhCallRecord record) {
        String dialStatus = "CONNECTED".equals(record.getStatus()) ? "CONNECTED" : "UNREACHED";
        UpdateWrapper<WhCallTaskCustomer> wrapper = new UpdateWrapper<>();
        wrapper.eq("call_record_id", record.getId())
                .eq("delete_flag", 0)
                .set("dial_status", dialStatus)
                .set("update_time", new Date());
        whCallTaskCustomerMapper.update(null, wrapper);
    }

    private Map<String, Object> result(WhCallRecord record, boolean duplicate, String message) {
        Map<String, Object> result = new LinkedHashMap<>(8);
        result.put("callId", record.getId());
        result.put("callNo", record.getCallNo());
        result.put("status", record.getStatus());
        result.put("durationSec", record.getDurationSec());
        result.put("fee", record.getFee() == null ? BigDecimal.ZERO : record.getFee());
        result.put("recordingReceived", hasText(record.getRecordingUrl()));
        result.put("duplicate", duplicate);
        result.put("message", message);
        return result;
    }

    /**
     * 状态归一：兼容常见线路商的回调状态写法，未知状态按时长推断
     */
    private String normalizeStatus(String rawStatus, int durationSec) {
        String status = rawStatus == null ? "" : rawStatus.trim().toUpperCase(Locale.ROOT);
        switch (status) {
            case "ANSWERED":
            case "ANSWER":
            case "TALKING":
            case "COMPLETED":
            case STATUS_CONNECTED:
                return STATUS_CONNECTED;
            case "NOANSWER":
            case "NO_ANSWERED":
            case "UNANSWERED":
            case "MISSED":
            case STATUS_NO_ANSWER:
                return STATUS_NO_ANSWER;
            case "LINE_BUSY":
            case STATUS_BUSY:
                return STATUS_BUSY;
            case "FAILED":
            case "CANCEL":
            case "CANCELED":
            case "CANCELLED":
            case STATUS_INVALID:
                return STATUS_INVALID;
            case STATUS_DIALING:
                return STATUS_DIALING;
            default:
                return durationSec > 0 ? STATUS_CONNECTED : STATUS_NO_ANSWER;
        }
    }

    /**
     * 状态合并：接通优先，避免乱序回调把已接通记录降级
     */
    private String mergeStatus(String current, String incoming) {
        if (current == null || current.isEmpty()) {
            return incoming;
        }
        return statusRank(incoming) >= statusRank(current) ? incoming : current;
    }

    private int statusRank(String status) {
        if (STATUS_CONNECTED.equals(status)) {
            return 4;
        }
        if (STATUS_BUSY.equals(status)) {
            return 3;
        }
        if (STATUS_NO_ANSWER.equals(status)) {
            return 2;
        }
        if (STATUS_INVALID.equals(status)) {
            return 1;
        }
        return 0;
    }

    private boolean isFinal(String status) {
        return status != null && FINAL_STATUSES.contains(status);
    }

    private int retentionMonths(WhCallRecord record) {
        if (record.getRetentionMonths() != null) {
            return record.getRetentionMonths();
        }
        String configured = whPlatformResolver.config("recording.retention.months", "6");
        try {
            return Integer.parseInt(configured.trim());
        } catch (Exception e) {
            return 6;
        }
    }

    private int parseDuration(Map<String, Object> body) {
        Object value = body.get("durationSec") == null ? body.get("duration") : body.get("durationSec");
        if (value == null) {
            return 0;
        }
        try {
            int duration = Integer.parseInt(value.toString().trim());
            return Math.max(duration, 0);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private Date plusMonths(Date date, int months) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        calendar.add(Calendar.MONTH, months);
        return calendar.getTime();
    }

    private Long toLong(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String text(Object value) {
        return value == null ? null : value.toString();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
