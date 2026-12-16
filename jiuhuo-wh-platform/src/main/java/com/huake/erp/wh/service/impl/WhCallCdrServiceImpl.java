package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhCallTask;
import com.huake.erp.wh.entity.WhCallTaskCustomer;
import com.huake.erp.wh.entity.WhSeat;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhBillingService;
import com.huake.erp.wh.service.WhCallCdrService;
import com.huake.erp.wh.service.WhPostcallService;
import com.huake.erp.wh.service.WhSeatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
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
    private WhCallTaskMapper whCallTaskMapper;

    @Resource
    private WhBillingService whBillingService;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    @Resource
    private WhPostcallService whPostcallService;

    @Resource
    private WhSeatService whSeatService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> handleCallback(Map<String, Object> body) {
        if (body == null || body.isEmpty()) {
            throw new IllegalArgumentException("回调报文不能为空");
        }
        WhCallRecord located = locateRecord(body);
        if (located == null) {
            throw new IllegalArgumentException("无法匹配通话记录");
        }
        Long tenantId = located.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("通话记录缺少租户信息，已拒绝本次回调");
        }
        // 回调无登录态：显式绑定记录所属租户/组织，后续读写都限定在该租户内
        WhPlatformResolver.bind(tenantId, located.getCallerOrgId());
        try {
            // 事务内加行锁重读，串行化同一通话的并发回调，避免先查后写导致状态/时长/金额互相覆盖
            WhCallRecord locked = lockRecord(located.getId());
            if (locked == null) {
                throw new IllegalStateException("通话记录不存在或已删除");
            }
            return apply(locked, body, tenantId);
        } finally {
            WhPlatformResolver.clear();
        }
    }

    /**
     * 事务内锁定通话记录；后续状态、时长、金额都以锁内读到的值为基线
     */
    private WhCallRecord lockRecord(Long callId) {
        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallRecord::getId, callId).last("FOR UPDATE");
        return whCallRecordMapper.selectOne(wrapper);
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
        boolean statusCovered = statusRank(incomingStatus) <= statusRank(currentStatus);
        // 幂等：已结束且状态、时长、录音都没有带来新信息，才视为重复投递
        if (finished && incomingDuration <= currentDuration && recordingCovered && statusCovered) {
            log.info("CDR 重复回调已忽略：callNo={}, callId={}", record.getCallNo(), record.getId());
            return result(record, true, "重复回调，已忽略");
        }

        String targetStatus = mergeStatus(currentStatus, incomingStatus);
        boolean finalStatus = isFinal(targetStatus);
        Date now = new Date();
        boolean hasRecording = recordingUrl != null || hasText(record.getRecordingUrl());
        Date endTime = record.getCallEndTime() == null && finalStatus ? now : record.getCallEndTime();
        Date recordingExpire = record.getRecordingExpire();
        if (recordingUrl != null || (hasRecording && recordingExpire == null)) {
            recordingExpire = plusMonths(now, retentionMonths(record));
        }

        // 接通时间：CDR 的 duration 是「接通后通话时长」，没有接通时间时反推回写，
        // 让 answer_time 始终是接通时刻而不是发起时刻，振铃部分不再进入计时。
        Date answerTime = record.getAnswerTime();
        boolean durationEstimated = answerTime == null && currentDuration > 0;
        if (answerTime == null && STATUS_CONNECTED.equals(targetStatus) && incomingDuration > 0) {
            Date derived = new Date((endTime == null ? now.getTime() : endTime.getTime()) - incomingDuration * 1000L);
            if (record.getCallTime() != null && derived.before(record.getCallTime())) {
                derived = record.getCallTime();
            }
            answerTime = derived;
        }
        int targetDuration = Math.max(currentDuration, incomingDuration);
        // 没有接通信号时算出的时长含振铃，属于估算值；CDR 权威时长直接替换，避免振铃被计费
        if (durationEstimated && incomingDuration > 0) {
            targetDuration = incomingDuration;
        }

        // 只有接通才计费；金额按最终时长重算，同一条用量按差额补记，保证状态/时长/金额一致
        BigDecimal fee = record.getFee() == null ? BigDecimal.ZERO : record.getFee();
        if (finalStatus) {
            fee = whBillingService.settle(record, targetStatus, targetDuration, tenantId, record.getCallerOrgId());
            if (fee == null) {
                fee = record.getFee() == null ? BigDecimal.ZERO : record.getFee();
            }
        }

        // 条件更新：以锁内读到的状态/时长为条件，避免并发回调互相覆盖已落库的结果
        UpdateWrapper<WhCallRecord> update = new UpdateWrapper<>();
        update.eq("id", record.getId());
        if (currentStatus == null) {
            update.isNull("status");
        } else {
            update.eq("status", currentStatus);
        }
        update.eq("duration_sec", currentDuration)
                .set("status", targetStatus)
                .set("duration_sec", targetDuration)
                .set("fee", fee)
                .set("update_time", now);
        if (endTime != null) {
            update.set("call_end_time", endTime);
        }
        if (record.getAnswerTime() == null && answerTime != null) {
            update.set("answer_time", answerTime);
        }
        if (recordingUrl != null) {
            update.set("recording_url", recordingUrl);
        }
        if (recordingExpire != null) {
            update.set("recording_expire", recordingExpire);
        }
        int updated = whCallRecordMapper.update(null, update);
        if (updated == 0) {
            throw new IllegalStateException("通话记录已被其它回调更新，请重试");
        }
        record.setStatus(targetStatus);
        record.setDurationSec(targetDuration);
        record.setFee(fee);
        record.setCallEndTime(endTime);
        if (record.getAnswerTime() == null && answerTime != null) {
            record.setAnswerTime(answerTime);
        }
        if (recordingUrl != null) {
            record.setRecordingUrl(recordingUrl);
        }
        if (recordingExpire != null) {
            record.setRecordingExpire(recordingExpire);
        }

        if (finalStatus || hasRecording) {
            ensureTranscript(record, tenantId);
        }
        if (finalStatus) {
            syncTaskCustomer(record);
            releaseSeatAfterCall(record);
            enqueuePostcallAfterCommit(record);
        }
        return result(record, false, "接收成功");
    }

    /**
     * CDR 回调结束通话后同步释放坐席占用：否则坐席会停留在振铃/通话中，
     * 无法小休或下线（真实环境以回调为准，手动挂断只是兜底）。
     */
    private void releaseSeatAfterCall(WhCallRecord record) {
        if (record.getCallerUserId() == null) {
            return;
        }
        try {
            WhSeat seat = whSeatService.findByUserId(record.getCallerUserId());
            if (seat == null) {
                return;
            }
            whSeatService.systemState(seat.getId(), "ACW", record.getId(), record.getTaskId(), "CDR 回调结束通话");
        } catch (Exception e) {
            // 坐席状态同步失败不影响话单结算，可由心跳/扫描任务兜底纠正
            log.warn("CDR 回调后同步坐席状态失败，callRecordId={}：{}", record.getId(), e.getMessage());
        }
    }

    /**
     * 后处理入队必须在 CDR 事务提交之后触发，避免「回调回滚但任务已派发」。
     */
    private void enqueuePostcallAfterCommit(WhCallRecord record) {
        final Long tenantId = record.getTenantId();
        final Long orgId = record.getCallerOrgId();
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            enqueuePostcall(record, tenantId, orgId);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                enqueuePostcall(record, tenantId, orgId);
            }
        });
    }

    private void enqueuePostcall(WhCallRecord record, Long tenantId, Long orgId) {
        WhPlatformResolver.bind(tenantId, orgId);
        try {
            whPostcallService.enqueueForRecord(record, "CALLBACK", null);
        } catch (Exception e) {
            // 后处理入队失败不影响回调结果，任务可由补偿扫描补入
            log.warn("后处理入队失败，callRecordId={}：{}", record.getId(), e.getMessage());
        } finally {
            WhPlatformResolver.clear();
        }
    }

    /**
     * 生成/保留转写占位记录：依赖 (tenant_id, call_record_id) 唯一键做 upsert，
     * 并发回调不会重复插入 PENDING 记录。
     */
    private void ensureTranscript(WhCallRecord record, Long tenantId) {
        // 重转写前清理软删行：唯一键含 delete_flag，避免反复软删/重建冲突
        whTranscriptMapper.deleteSoftDeleted(tenantId, record.getId());
        whTranscriptMapper.upsertPending(tenantId, record.getId());
    }

    /**
     * 同步外呼任务名单的拨打状态，避免回调完成后名单仍停在「回拨中」。
     * 用列名构造 UpdateWrapper，不做实体元数据解析，纯单元测试环境也能直接跑通。
     */
    private void syncTaskCustomer(WhCallRecord record) {
        boolean connected = "CONNECTED".equals(record.getStatus());
        String dialStatus = connected ? "CONNECTED" : "UNREACHED";
        LambdaQueryWrapper<WhCallTaskCustomer> query = new LambdaQueryWrapper<>();
        query.eq(WhCallTaskCustomer::getCallRecordId, record.getId())
                .eq(WhCallTaskCustomer::getDeleteFlag, 0);
        List<WhCallTaskCustomer> customers = whCallTaskCustomerMapper.selectList(query);
        if (customers == null || customers.isEmpty()) {
            return;
        }
        // 未接通时按任务重试策略写入下次可重试时间，扫描任务到点后自动回到待拨
        WhCallTask task = null;
        if (record.getTaskId() != null) {
            try {
                task = whCallTaskMapper.selectById(record.getTaskId());
            } catch (Exception e) {
                log.warn("回写任务重试时间失败，taskId={}：{}", record.getTaskId(), e.getMessage());
            }
        }
        int retryMax = task == null || task.getRetryMax() == null ? 0 : task.getRetryMax();
        int interval = task == null || task.getRetryIntervalSec() == null ? 1800 : task.getRetryIntervalSec();
        Date nextRetry = connected || retryMax <= 0 ? null : new Date(System.currentTimeMillis() + interval * 1000L);
        String failCode = connected ? null : ("BUSY".equals(record.getStatus()) ? "BUSY"
                : "INVALID".equals(record.getStatus()) ? "INVALID" : "NO_ANSWER");
        for (WhCallTaskCustomer customer : customers) {
            customer.setDialStatus(dialStatus);
            customer.setFailCode(failCode);
            customer.setNextRetryTime(nextRetry);
            whCallTaskCustomerMapper.updateById(customer);
        }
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
