package com.huake.erp.wh.service.impl;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.ai.WhAsrClient;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.dao.mapper.WhErpWritebackLogMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhPostcallAttemptMapper;
import com.huake.erp.wh.dao.mapper.WhPostcallTaskMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhConfig;
import com.huake.erp.wh.entity.WhErpWritebackLog;
import com.huake.erp.wh.entity.WhOperationAudit;
import com.huake.erp.wh.entity.WhPostcallAttempt;
import com.huake.erp.wh.entity.WhPostcallTask;
import com.huake.erp.wh.entity.WhTranscript;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhAiAnalysisService;
import com.huake.erp.wh.service.WhPostcallService;
import com.huake.erp.wh.support.WhErpWritebackClient;
import com.huake.erp.wh.support.WhRecordingLocalizer;
import com.huake.erp.wh.support.WhRecordingStore;
import com.huake.erp.wh.support.WhTargetType;
import com.huake.erp.wh.vo.req.WhPostcallPageReqVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 通话后处理流水线实现。
 *
 * <p>关键约束：</p>
 * <ol>
 *   <li>幂等键 {@code recordId:stage} 由唯一键兜底，重复回调不新增任务；</li>
 *   <li>任务必须 {@code UPDATE ... WHERE status='PENDING'} 抢占成功才执行，多实例安全；</li>
 *   <li>失败按 1m → 5m → 15m → 1h → 6h 退避，超过最大重试置 DEAD；</li>
 *   <li>RUNNING 超时由补偿任务回收为 PENDING，绝不丢任务；</li>
 *   <li>ERP 写回默认关闭，只写白名单字段，同一内容指纹只写一次。</li>
 * </ol>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Service
@Slf4j
public class WhPostcallServiceImpl implements WhPostcallService {

    public static final String STAGE_ASR = "ASR";

    public static final String STAGE_SUMMARY = "SUMMARY";

    public static final String STAGE_ERP = "ERP_WRITEBACK";

    private static final String STATUS_PENDING = "PENDING";

    private static final String STATUS_RUNNING = "RUNNING";

    private static final String STATUS_SUCCESS = "SUCCESS";

    private static final String STATUS_FAILED = "FAILED";

    private static final String STATUS_SKIPPED = "SKIPPED";

    private static final String STATUS_DEAD = "DEAD";

    /** 退避序列：1m / 5m / 15m / 1h / 6h */
    private static final long[] BACKOFF_MINUTES = {1, 5, 15, 60, 360};

    private static final String CONNECTED = "CONNECTED";

    private static final String COMPLETED = "COMPLETED";

    @Resource
    private WhPostcallTaskMapper whPostcallTaskMapper;

    @Resource
    private WhPostcallAttemptMapper whPostcallAttemptMapper;

    @Resource
    private WhErpWritebackLogMapper whErpWritebackLogMapper;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhTranscriptMapper whTranscriptMapper;

    @Resource
    private WhConfigMapper whConfigMapper;

    @Resource
    private WhOperationAuditMapper whOperationAuditMapper;

    @Resource
    private WhAsrClient whAsrClient;

    @Resource
    private WhAiAnalysisService whAiAnalysisService;

    @Resource
    private WhRecordingStore whRecordingStore;

    @Resource
    private WhRecordingLocalizer whRecordingLocalizer;

    @Resource
    private WhErpWritebackClient whErpWritebackClient;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    // ==================================================================
    // 入队
    // ==================================================================

    @Override
    public int enqueueForRecord(WhCallRecord record, String triggerSource, Long operatorId) {
        if (record == null || record.getId() == null || record.getTenantId() == null) {
            return 0;
        }
        Long recordId = record.getId();
        Long tenantId = record.getTenantId();
        boolean onlyConnected = boolConfig("postcall.onlyConnected", true);
        int minDurationSec = intConfig("postcall.minDurationSec", 5);
        if (onlyConnected && !isConnected(record.getStatus())) {
            refreshRecordStatus(recordId, tenantId);
            return 0;
        }
        int duration = record.getDurationSec() == null ? 0 : record.getDurationSec();
        if (minDurationSec > 0 && duration < minDurationSec) {
            refreshRecordStatus(recordId, tenantId);
            return 0;
        }
        boolean autoAsr = boolConfig("postcall.autoTranscribe", true);
        boolean autoSummary = boolConfig("postcall.autoSummary", true);
        boolean erpEnabled = boolConfig("postcall.erpWriteback.enabled", false);
        if (!autoAsr && !autoSummary && !erpEnabled) {
            return 0;
        }

        int created = 0;
        boolean hasRecording = StringUtils.hasText(record.getRecordingUrl());
        if (autoAsr) {
            WhPostcallTask task = newTask(record, STAGE_ASR, triggerSource, operatorId);
            if (!hasRecording) {
                // 没有录音直接终态，不浪费重试次数与 ASR 费用
                task.setStatus(STATUS_SKIPPED);
                task.setErrorCode("RECORDING_UNAVAILABLE");
                task.setErrorMsg("通话没有录音文件，无法转写");
                task.setFinishTime(new Date());
            }
            created += whPostcallTaskMapper.insertIgnore(task);
        } else if (autoSummary) {
            WhTranscript transcript = findTranscript(recordId);
            if (transcript != null && "DONE".equals(transcript.getStatus())) {
                created += whPostcallTaskMapper.insertIgnore(newTask(record, STAGE_SUMMARY, triggerSource, operatorId));
            }
        }
        boolean requireSummary = boolConfig("postcall.erp.requireSummary", true);
        if (!autoAsr && !autoSummary && erpEnabled && !requireSummary) {
            created += whPostcallTaskMapper.insertIgnore(newTask(record, STAGE_ERP, triggerSource, operatorId));
        }
        if (created > 0) {
            refreshRecordStatus(recordId, tenantId);
        }
        return created;
    }

    /**
     * 构造一个 PENDING 任务；id 由雪花算法预先生成，任务编号取 id 保证唯一。
     */
    private WhPostcallTask newTask(WhCallRecord record, String stage, String triggerSource, Long operatorId) {
        long id = IdWorker.getId();
        WhPostcallTask task = new WhPostcallTask();
        task.setId(id);
        task.setTenantId(record.getTenantId());
        task.setCallRecordId(record.getId());
        task.setTaskNo("PC" + new SimpleDateFormat("yyyyMMdd").format(new Date()) + id);
        task.setStage(stage);
        task.setStatus(STATUS_PENDING);
        task.setRetryCount(0);
        task.setMaxRetry(intConfig("postcall.maxRetry", 5));
        task.setTriggerSource(triggerSource == null ? "CALLBACK" : triggerSource);
        task.setIdemKey(record.getId() + ":" + stage);
        task.setOperatorId(operatorId);
        task.setCreateTime(new Date());
        task.setDeleteFlag(0);
        return task;
    }

    private boolean isConnected(String status) {
        return CONNECTED.equals(status) || COMPLETED.equals(status);
    }

    // ==================================================================
    // 执行
    // ==================================================================

    @Override
    public List<WhPostcallTask> pendingTasks(int limit) {
        int safeLimit = limit <= 0 ? 50 : limit;
        List<WhPostcallTask> tasks = whPostcallTaskMapper.selectDispatchable(safeLimit);
        return tasks == null ? Collections.emptyList() : tasks;
    }

    @Override
    public int dispatchPending(int limit) {
        int processed = 0;
        for (WhPostcallTask task : pendingTasks(limit)) {
            if (executeTask(task)) {
                processed++;
            }
        }
        return processed;
    }

    @Override
    public boolean executeTask(WhPostcallTask task) {
        if (task == null || task.getId() == null) {
            return false;
        }
        // 抢占：只有把 PENDING 改成 RUNNING 成功的一方才执行，多实例部署天然互斥
        if (whPostcallTaskMapper.claim(task.getId()) == 0) {
            return false;
        }
        task.setStatus(STATUS_RUNNING);
        long start = System.currentTimeMillis();
        StageResult result;
        try {
            result = runStage(task);
        } catch (Exception e) {
            result = StageResult.failed(errorCodeOf(task.getStage()), brief(e.getMessage()), true);
        }
        int durationMs = (int) Math.min(Integer.MAX_VALUE, System.currentTimeMillis() - start);
        task.setDurationMs(durationMs);
        task.setFinishTime(new Date());
        if (result.success || result.skipped) {
            task.setStatus(result.skipped ? STATUS_SKIPPED : STATUS_SUCCESS);
            task.setErrorCode(result.errorCode);
            task.setErrorMsg(brief(result.errorMsg));
            task.setNextRetryTime(null);
            if (result.outputJson != null) {
                task.setOutputJson(result.outputJson);
            }
            saveTaskState(task, false);
            writeAttempt(task, STATUS_SUCCESS, result, durationMs);
            if (result.skipped && "NO_CHANGE".equals(result.errorCode)) {
                cascade(task);
            } else if (!result.skipped) {
                cascade(task);
            }
        } else {
            handleFailure(task, result, durationMs);
        }
        refreshRecordStatus(task.getCallRecordId(), task.getTenantId());
        return true;
    }

    private void handleFailure(WhPostcallTask task, StageResult result, int durationMs) {
        int retry = (task.getRetryCount() == null ? 0 : task.getRetryCount()) + 1;
        int maxRetry = task.getMaxRetry() == null ? intConfig("postcall.maxRetry", 5) : task.getMaxRetry();
        Date now = new Date();
        task.setRetryCount(retry);
        task.setErrorCode(result.errorCode);
        task.setErrorMsg(brief(result.errorMsg));
        task.setFinishTime(now);
        if (!result.retryable) {
            // 不可重试：直接终态，不浪费重试次数
            task.setStatus("TARGET_NOT_EXIST".equals(result.errorCode) || "RECORDING_NOT_FOUND".equals(result.errorCode)
                    ? STATUS_SKIPPED : STATUS_FAILED);
            task.setNextRetryTime(null);
        } else if (retry > maxRetry) {
            task.setStatus(STATUS_DEAD);
            task.setNextRetryTime(null);
        } else {
            task.setStatus(STATUS_FAILED);
            long backoff = BACKOFF_MINUTES[Math.min(retry - 1, BACKOFF_MINUTES.length - 1)];
            task.setNextRetryTime(new Date(now.getTime() + backoff * 60_000L));
        }
        saveTaskState(task, false);
        writeAttempt(task, STATUS_FAILED, result, durationMs);
    }

    /**
     * 显式 set 任务状态列：updateById 会忽略 null，导致 next_retry_time / error_code 清不掉，
     * 手动重试要等旧退避、不可重试的错误会被补偿扫描反复入队，所以这里统一用 UpdateWrapper 写。
     */
    private void saveTaskState(WhPostcallTask task, boolean withStartTime) {
        LambdaUpdateWrapper<WhPostcallTask> update = new LambdaUpdateWrapper<>();
        update.eq(WhPostcallTask::getId, task.getId())
                .set(WhPostcallTask::getStatus, task.getStatus())
                .set(WhPostcallTask::getRetryCount, task.getRetryCount())
                .set(WhPostcallTask::getErrorCode, task.getErrorCode())
                .set(WhPostcallTask::getErrorMsg, task.getErrorMsg())
                .set(WhPostcallTask::getNextRetryTime, task.getNextRetryTime())
                .set(WhPostcallTask::getFinishTime, task.getFinishTime())
                .set(WhPostcallTask::getDurationMs, task.getDurationMs())
                .set(WhPostcallTask::getUpdateTime, task.getUpdateTime() == null ? new Date() : task.getUpdateTime());
        if (withStartTime) {
            update.set(WhPostcallTask::getStartTime, task.getStartTime());
        }
        if (task.getOutputJson() != null) {
            update.set(WhPostcallTask::getOutputJson, task.getOutputJson());
        }
        if (task.getOperatorId() != null) {
            update.set(WhPostcallTask::getOperatorId, task.getOperatorId());
        }
        if (task.getTriggerSource() != null) {
            update.set(WhPostcallTask::getTriggerSource, task.getTriggerSource());
        }
        whPostcallTaskMapper.update(null, update);
    }

    /**
     * 阶段执行成功后串起下一阶段；失败不阻塞其它阶段。
     */
    private void cascade(WhPostcallTask task) {
        WhCallRecord record = whCallRecordMapper.selectById(task.getCallRecordId());
        if (record == null) {
            return;
        }
        boolean autoSummary = boolConfig("postcall.autoSummary", true);
        boolean erpEnabled = boolConfig("postcall.erpWriteback.enabled", false);
        boolean requireSummary = boolConfig("postcall.erp.requireSummary", true);
        if (STAGE_ASR.equals(task.getStage())) {
            if (autoSummary) {
                whPostcallTaskMapper.insertIgnore(newTask(record, STAGE_SUMMARY, "SCHEDULE", null));
            } else if (erpEnabled && !requireSummary) {
                whPostcallTaskMapper.insertIgnore(newTask(record, STAGE_ERP, "SCHEDULE", null));
            }
        } else if (STAGE_SUMMARY.equals(task.getStage())) {
            if (erpEnabled) {
                whPostcallTaskMapper.insertIgnore(newTask(record, STAGE_ERP, "SCHEDULE", null));
            }
        }
    }

    private void writeAttempt(WhPostcallTask task, String status, StageResult result, int durationMs) {
        try {
            WhPostcallAttempt attempt = new WhPostcallAttempt();
            attempt.setTaskId(task.getId());
            attempt.setStage(task.getStage());
            attempt.setAttemptNo((task.getRetryCount() == null ? 0 : task.getRetryCount()) + 1);
            attempt.setStatus(status);
            attempt.setErrorCode(result.errorCode);
            attempt.setErrorMsg(brief(result.errorMsg));
            attempt.setDurationMs(durationMs);
            attempt.setExecutor(Thread.currentThread().getName());
            attempt.setTenantId(task.getTenantId());
            attempt.setCreateTime(new Date());
            whPostcallAttemptMapper.insert(attempt);
        } catch (Exception e) {
            log.warn("后处理 attempt 落库失败，taskId={}：{}", task.getId(), e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // 各阶段实现
    // ------------------------------------------------------------------

    private StageResult runStage(WhPostcallTask task) {
        if (STAGE_ASR.equals(task.getStage())) {
            return runAsr(task);
        }
        if (STAGE_SUMMARY.equals(task.getStage())) {
            return runSummary(task);
        }
        if (STAGE_ERP.equals(task.getStage())) {
            return runErpWriteback(task);
        }
        return StageResult.failed("UNKNOWN_STAGE", "未知阶段：" + task.getStage(), false);
    }

    private StageResult runAsr(WhPostcallTask task) {
        WhCallRecord record = whCallRecordMapper.selectById(task.getCallRecordId());
        if (record == null) {
            return StageResult.skipped("TARGET_NOT_EXIST", "通话记录已删除");
        }
        String url = record.getRecordingUrl();
        if (!StringUtils.hasText(url)) {
            return StageResult.skipped("RECORDING_NOT_FOUND", "通话没有录音文件");
        }
        // 远端录音先本地化，失败可重试
        if (!whRecordingLocalizer.isLocal(url)) {
            try {
                String localUrl = whRecordingLocalizer.localize(record.getId(), url);
                record.setRecordingUrl(localUrl);
                record.setRecordingLocal(1);
                whCallRecordMapper.updateById(record);
                url = localUrl;
            } catch (Exception e) {
                return StageResult.failed("RECORDING_UNAVAILABLE", "录音下载失败：" + brief(e.getMessage()), true);
            }
        }
        String key = whRecordingStore.keyOf(url);
        if (key == null) {
            return StageResult.skipped("RECORDING_NOT_FOUND", "没有可读取的平台录音文件");
        }
        if (!whAsrClient.available()) {
            return StageResult.failed("ASR_UNAVAILABLE", "未配置语音识别服务（asr.apiKey）", false);
        }
        WhTranscript transcript = findTranscript(record.getId());
        boolean create = transcript == null;
        if (create) {
            transcript = new WhTranscript();
            transcript.setCallRecordId(record.getId());
            transcript.setDeleteFlag(0);
            transcript.setCreateTime(new Date());
            transcript.setRetryCount(0);
            transcript.setTranscriptVersion(1);
        } else {
            int version = transcript.getTranscriptVersion() == null ? 1 : transcript.getTranscriptVersion();
            // 重新识别时版本自增，内容未变时小结阶段可判定为 NO_CHANGE
            transcript.setTranscriptVersion(StringUtils.hasText(transcript.getFullText()) ? version + 1 : version);
            transcript.setRetryCount((transcript.getRetryCount() == null ? 0 : transcript.getRetryCount()) + 1);
        }
        transcript.setStatus(STATUS_RUNNING);
        transcript.setSource("AUTO_PIPELINE");
        transcript.setLastError("");
        transcript.setUpdateTime(new Date());
        if (create) {
            whTranscriptMapper.insert(transcript);
        } else {
            whTranscriptMapper.updateById(transcript);
        }
        try {
            byte[] audio = whRecordingStore.read(key);
            String text = whAsrClient.transcribe(audio, whRecordingStore.mimeType(key));
            String finalText = text == null ? "" : text;
            transcript.setStatus("DONE");
            transcript.setFullText(finalText);
            transcript.setAsrProvider(whAsrClient.model());
            transcript.setLastError("");
            transcript.setUpdateTime(new Date());
            whTranscriptMapper.updateById(transcript);
            record.setTranscriptText(finalText);
            whCallRecordMapper.updateById(record);

            Map<String, Object> output = new LinkedHashMap<>(4);
            output.put("transcriptVersion", transcript.getTranscriptVersion());
            output.put("charCount", finalText.length());
            return StageResult.ok(JSON.toJSONString(output));
        } catch (Exception e) {
            transcript.setStatus("FAILED");
            transcript.setLastError(brief(e.getMessage()));
            transcript.setUpdateTime(new Date());
            whTranscriptMapper.updateById(transcript);
            return StageResult.failed("ASR_FAILED", "语音识别失败：" + brief(e.getMessage()), true);
        }
    }

    private StageResult runSummary(WhPostcallTask task) {
        WhCallRecord record = whCallRecordMapper.selectById(task.getCallRecordId());
        if (record == null) {
            return StageResult.skipped("TARGET_NOT_EXIST", "通话记录已删除");
        }
        if (!StringUtils.hasText(record.getTranscriptText())) {
            return StageResult.skipped("NO_TRANSCRIPT", "没有转写文本，跳过小结");
        }
        WhTranscript transcript = findTranscript(record.getId());
        int version = transcript == null || transcript.getTranscriptVersion() == null ? 0 : transcript.getTranscriptVersion();
        Integer inputVersion = inputVersionOf(task.getInputJson());
        if (inputVersion != null && inputVersion == version && StringUtils.hasText(record.getSummaryText())) {
            return StageResult.skipped("NO_CHANGE", "转写版本未变化，小结沿用上次结果");
        }
        String aiText;
        try {
            aiText = whAiAnalysisService.tryAiSummary(record.getId());
        } catch (Exception e) {
            return StageResult.failed("AI_FAILED", "AI 小结失败：" + brief(e.getMessage()), true);
        }
        String summaryText = StringUtils.hasText(aiText) ? aiText : record.getSummaryText();
        if (!StringUtils.hasText(summaryText)) {
            summaryText = buildFallbackSummary(record);
        }
        String summaryCode = record.getSummaryCode();
        if (!StringUtils.hasText(summaryCode)) {
            summaryCode = buildSummaryCode(record);
            record.setSummaryCode(summaryCode);
        }
        record.setSummaryText(summaryText);
        whCallRecordMapper.updateById(record);

        Map<String, Object> output = new LinkedHashMap<>(4);
        output.put("summaryCode", summaryCode);
        output.put("aiGenerated", StringUtils.hasText(aiText));
        output.put("transcriptVersion", version);
        task.setInputJson(JSON.toJSONString(Collections.singletonMap("transcriptVersion", version)));
        return StageResult.ok(JSON.toJSONString(output));
    }

    private StageResult runErpWriteback(WhPostcallTask task) {
        if (!whErpWritebackClient.enabled()) {
            return StageResult.skipped("ERP_DISABLED", "ERP 写回开关未开启");
        }
        WhCallRecord record = whCallRecordMapper.selectById(task.getCallRecordId());
        if (record == null) {
            return StageResult.skipped("TARGET_NOT_EXIST", "通话记录已删除");
        }
        if (record.getTargetId() == null || WhTargetType.isOther(record.getTargetType())) {
            return StageResult.skipped("TARGET_NOT_EXIST", "公共外呼/未建档，无需写回档案");
        }
        boolean requireSummary = boolConfig("postcall.erp.requireSummary", true);
        if (requireSummary && !StringUtils.hasText(record.getSummaryText())) {
            return StageResult.skipped("SUMMARY_REQUIRED", "写回前必须有小结");
        }
        Map<String, Object> payload = buildWritebackPayload(record);
        String payloadJson = JSON.toJSONString(payload);
        String payloadHash = md5(record.getTargetType() + "|" + record.getTargetId() + "|" + payloadJson);
        WhErpWritebackLog exist = whErpWritebackLogMapper.selectByHash(record.getTenantId(), record.getId(), payloadHash);
        if (exist != null && STATUS_SUCCESS.equals(exist.getResult())) {
            return StageResult.skipped("NO_CHANGE", "同一内容已写回成功，不重复写");
        }
        WhErpWritebackClient.PushResult push = whErpWritebackClient.push(
                record.getTenantId() + "-" + record.getId() + "-" + task.getStage() + "-"
                        + ((task.getRetryCount() == null ? 0 : task.getRetryCount()) + 1),
                payloadJson);
        WhErpWritebackLog logRow = new WhErpWritebackLog();
        logRow.setId(IdWorker.getId());
        logRow.setCallRecordId(record.getId());
        logRow.setTargetType(record.getTargetType());
        logRow.setTargetId(record.getTargetId());
        logRow.setPayloadJson(payloadJson);
        logRow.setPayloadHash(payloadHash);
        logRow.setResult(push.isSuccess() ? STATUS_SUCCESS : STATUS_FAILED);
        logRow.setResponseMsg(brief(push.getMessage()));
        logRow.setTenantId(record.getTenantId());
        logRow.setCreateTime(new Date());
        try {
            whErpWritebackLogMapper.upsertResult(logRow);
        } catch (Exception e) {
            log.warn("ERP 写回审计落库失败，recordId={}：{}", record.getId(), e.getMessage());
        }
        if (push.isSuccess()) {
            Map<String, Object> output = new LinkedHashMap<>(4);
            output.put("result", STATUS_SUCCESS);
            output.put("code", push.getCode());
            output.put("response", brief(push.getMessage()));
            return StageResult.ok(JSON.toJSONString(output));
        }
        return StageResult.failed(push.isRetryable() ? "ERP_FAILED" : "ERP_REJECTED",
                "ERP 写回失败：" + brief(push.getMessage()), push.isRetryable());
    }

    /**
     * ERP 写回白名单：永久排除金额、评分、线路与内部备注。
     */
    private Map<String, Object> buildWritebackPayload(WhCallRecord record) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("followType", "OUTBOUND");
        if (record.getCallTime() != null) {
            payload.put("followTime", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(record.getCallTime()));
        }
        payload.put("followResult", isConnected(record.getStatus()) ? "CONNECTED" : "UNREACHED");
        String remark = record.getSummaryText();
        payload.put("followRemark", remark == null ? "" : (remark.length() > 500 ? remark.substring(0, 500) : remark));
        // 下次跟进时间由 AI 抽取，一期未提供时置空，避免臆造
        payload.put("nextFollowTime", null);
        if (boolConfig("postcall.erp.pushRecording", false) && StringUtils.hasText(record.getRecordingUrl())) {
            payload.put("recordingUrl", record.getRecordingUrl());
        }
        return payload;
    }

    // ==================================================================
    // 状态汇总
    // ==================================================================

    @Override
    public Map<String, Object> status(Long recordId) {
        WhCallRecord record = whCallRecordMapper.selectById(recordId);
        if (record == null) {
            return null;
        }
        List<WhPostcallTask> tasks = listTasks(recordId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recordId", String.valueOf(recordId));
        result.put("callNo", record.getCallNo());
        result.put("postcallStatus", aggregate(tasks));
        Map<String, Object> recording = new LinkedHashMap<>();
        recording.put("url", record.getRecordingUrl());
        recording.put("local", record.getRecordingLocal() != null && record.getRecordingLocal() == 1
                || whRecordingStore.isLocal(record.getRecordingUrl()));
        recording.put("durationSec", record.getDurationSec());
        result.put("recording", recording);
        result.put("stages", stagesOf(tasks));
        result.put("timeline", timelineOf(tasks));
        return result;
    }

    @Override
    public Map<Long, Map<String, Object>> batchStatus(List<Long> recordIds) {
        Map<Long, Map<String, Object>> result = new HashMap<>();
        if (recordIds == null || recordIds.isEmpty()) {
            return result;
        }
        // 一次查全部任务，避免每条通话一次查询
        LambdaQueryWrapper<WhPostcallTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(WhPostcallTask::getCallRecordId, recordIds).eq(WhPostcallTask::getDeleteFlag, 0);
        List<WhPostcallTask> tasks = whPostcallTaskMapper.selectList(wrapper);
        Map<Long, List<WhPostcallTask>> grouped = new HashMap<>();
        for (WhPostcallTask task : tasks) {
            grouped.computeIfAbsent(task.getCallRecordId(), key -> new ArrayList<>()).add(task);
        }
        for (Long recordId : recordIds) {
            List<WhPostcallTask> rows = grouped.getOrDefault(recordId, Collections.emptyList());
            Map<String, Object> item = new LinkedHashMap<>(2);
            item.put("postcallStatus", aggregate(rows));
            item.put("stages", stagesOf(rows));
            result.put(recordId, item);
        }
        return result;
    }

    private List<WhPostcallTask> listTasks(Long recordId) {
        LambdaQueryWrapper<WhPostcallTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPostcallTask::getCallRecordId, recordId)
                .eq(WhPostcallTask::getDeleteFlag, 0)
                .orderByAsc(WhPostcallTask::getId);
        List<WhPostcallTask> tasks = whPostcallTaskMapper.selectList(wrapper);
        return tasks == null ? Collections.emptyList() : tasks;
    }

    private String aggregate(List<WhPostcallTask> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            return "NONE";
        }
        int success = 0;
        int failed = 0;
        boolean running = false;
        boolean pending = false;
        for (WhPostcallTask task : tasks) {
            String status = task.getStatus();
            if (STATUS_RUNNING.equals(status)) {
                running = true;
            } else if (STATUS_PENDING.equals(status)) {
                pending = true;
            } else if (STATUS_SUCCESS.equals(status)) {
                success++;
            } else if (STATUS_FAILED.equals(status) || STATUS_DEAD.equals(status)) {
                failed++;
            }
        }
        if (running) {
            return "RUNNING";
        }
        if (pending) {
            return "PENDING";
        }
        if (failed > 0) {
            return success > 0 ? "PARTIAL" : STATUS_FAILED;
        }
        return success > 0 ? STATUS_SUCCESS : STATUS_SKIPPED;
    }

    private void refreshRecordStatus(Long recordId, Long tenantId) {
        if (recordId == null) {
            return;
        }
        try {
            List<WhPostcallTask> tasks = listTasks(recordId);
            // 用列名构造 UpdateWrapper，避免单元测试环境缺少 Lambda 元数据缓存
            com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<WhCallRecord> update =
                    new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<>();
            update.eq("id", recordId)
                    .set("postcall_status", aggregate(tasks))
                    .set("postcall_update_time", new Date());
            whCallRecordMapper.update(null, update);
        } catch (Exception e) {
            log.warn("刷新通话后处理状态失败，recordId={}：{}", recordId, e.getMessage());
        }
    }

    private List<Map<String, Object>> stagesOf(List<WhPostcallTask> tasks) {
        List<Map<String, Object>> stages = new ArrayList<>();
        for (WhPostcallTask task : tasks) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("taskId", String.valueOf(task.getId()));
            item.put("stage", task.getStage());
            item.put("status", task.getStatus());
            item.put("retryCount", task.getRetryCount());
            item.put("durationMs", task.getDurationMs());
            item.put("errorCode", task.getErrorCode());
            item.put("errorMsg", task.getErrorMsg());
            item.put("startTime", task.getStartTime());
            item.put("finishTime", task.getFinishTime());
            item.put("nextRetryTime", task.getNextRetryTime());
            item.put("output", parseJson(task.getOutputJson()));
            stages.add(item);
        }
        return stages;
    }

    private List<Map<String, Object>> timelineOf(List<WhPostcallTask> tasks) {
        List<Map<String, Object>> timeline = new ArrayList<>();
        for (WhPostcallTask task : tasks) {
            Map<String, Object> start = new LinkedHashMap<>(4);
            start.put("time", task.getStartTime() == null ? task.getCreateTime() : task.getStartTime());
            start.put("event", task.getStage() + "_START");
            timeline.add(start);
            if (task.getFinishTime() != null) {
                Map<String, Object> end = new LinkedHashMap<>(4);
                end.put("time", task.getFinishTime());
                end.put("event", task.getStage() + "_" + (task.getStatus() == null ? "" : task.getStatus()));
                timeline.add(end);
            }
        }
        return timeline;
    }

    private Map<String, Object> parseJson(String json) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        try {
            return JSON.parseObject(json);
        } catch (Exception e) {
            return null;
        }
    }

    private Integer inputVersionOf(String inputJson) {
        Map<String, Object> map = parseJson(inputJson);
        if (map == null || map.get("transcriptVersion") == null) {
            return null;
        }
        try {
            return Integer.parseInt(map.get("transcriptVersion").toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ==================================================================
    // 运维查询
    // ==================================================================

    @Override
    public Map<String, Object> page(WhPostcallPageReqVo reqVo) {
        WhPostcallPageReqVo query = reqVo == null ? new WhPostcallPageReqVo() : reqVo;
        int pageNum = query.getPageNum() == null || query.getPageNum() <= 0 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() <= 0 ? 20 : Math.min(query.getPageSize(), 200);
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        TenantIgnoreContext.setIgnore(true);
        try {
            LambdaQueryWrapper<WhPostcallTask> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhPostcallTask::getDeleteFlag, 0);
            if (query.getTenantId() != null) {
                wrapper.eq(WhPostcallTask::getTenantId, query.getTenantId());
            }
            if (StringUtils.hasText(query.getStage())) {
                wrapper.eq(WhPostcallTask::getStage, query.getStage());
            }
            if (StringUtils.hasText(query.getStatus())) {
                wrapper.eq(WhPostcallTask::getStatus, query.getStatus());
            } else if (Boolean.TRUE.equals(query.getOnlyFailed())) {
                wrapper.in(WhPostcallTask::getStatus, STATUS_FAILED, STATUS_DEAD);
            }
            if (StringUtils.hasText(query.getErrorCode())) {
                wrapper.eq(WhPostcallTask::getErrorCode, query.getErrorCode());
            }
            if (query.getStartTime() != null) {
                wrapper.ge(WhPostcallTask::getCreateTime, query.getStartTime());
            }
            if (query.getEndTime() != null) {
                wrapper.le(WhPostcallTask::getCreateTime, query.getEndTime());
            }
            wrapper.orderByDesc(WhPostcallTask::getId);
            Page<WhPostcallTask> page = whPostcallTaskMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
            List<WhPostcallTask> records = page.getRecords();

            // 批量补齐通话编号与被叫，避免逐行查询
            Set<Long> recordIds = new LinkedHashSet<>();
            for (WhPostcallTask task : records) {
                if (task.getCallRecordId() != null) {
                    recordIds.add(task.getCallRecordId());
                }
            }
            Map<Long, WhCallRecord> recordMap = new HashMap<>();
            if (!recordIds.isEmpty()) {
                List<WhCallRecord> callRecords = whCallRecordMapper.selectBatchIds(recordIds);
                for (WhCallRecord record : callRecords) {
                    recordMap.put(record.getId(), record);
                }
            }
            List<Map<String, Object>> rows = new ArrayList<>(records.size());
            for (WhPostcallTask task : records) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("taskId", String.valueOf(task.getId()));
                row.put("taskNo", task.getTaskNo());
                row.put("tenantId", String.valueOf(task.getTenantId()));
                row.put("callRecordId", String.valueOf(task.getCallRecordId()));
                WhCallRecord call = recordMap.get(task.getCallRecordId());
                row.put("callNo", call == null ? null : call.getCallNo());
                row.put("calleePhone", call == null ? null : call.getCalleePhone());
                row.put("stage", task.getStage());
                row.put("status", task.getStatus());
                row.put("retryCount", task.getRetryCount());
                row.put("maxRetry", task.getMaxRetry());
                row.put("errorCode", task.getErrorCode());
                row.put("errorMsg", task.getErrorMsg());
                row.put("nextRetryTime", task.getNextRetryTime());
                row.put("durationMs", task.getDurationMs());
                row.put("triggerSource", task.getTriggerSource());
                row.put("createTime", task.getCreateTime());
                row.put("finishTime", task.getFinishTime());
                rows.add(row);
            }
            Map<String, Object> result = new LinkedHashMap<>(2);
            result.put("total", page.getTotal());
            result.put("list", rows);
            return result;
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }
    }

    @Override
    public Map<String, Object> statistics() {
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        TenantIgnoreContext.setIgnore(true);
        try {
            List<Map<String, Object>> rows = whPostcallTaskMapper.statisticsByStage();
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("asr", emptyStat());
            result.put("summary", emptyStat());
            result.put("erp", emptyStat());
            if (rows != null) {
                for (Map<String, Object> row : rows) {
                    String stage = String.valueOf(row.get("stage"));
                    Map<String, Object> stat = new LinkedHashMap<>();
                    long total = longOf(row.get("total"));
                    long success = longOf(row.get("success"));
                    long failed = longOf(row.get("failed"));
                    stat.put("total", total);
                    stat.put("success", success);
                    stat.put("failed", failed);
                    stat.put("successRate", total == 0 ? 0.0 : Math.round(success * 1000.0 / total) / 10.0);
                    stat.put("avgMs", longOf(row.get("avgMs")));
                    if (STAGE_ASR.equals(stage)) {
                        result.put("asr", stat);
                    } else if (STAGE_SUMMARY.equals(stage)) {
                        result.put("summary", stat);
                    } else if (STAGE_ERP.equals(stage)) {
                        result.put("erp", stat);
                    }
                }
            }
            List<Map<String, Object>> topErrors = whPostcallTaskMapper.topErrors();
            result.put("topErrors", topErrors == null ? Collections.emptyList() : topErrors);
            return result;
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }
    }

    private Map<String, Object> emptyStat() {
        Map<String, Object> stat = new LinkedHashMap<>();
        stat.put("total", 0);
        stat.put("success", 0);
        stat.put("failed", 0);
        stat.put("successRate", 0.0);
        stat.put("avgMs", 0);
        return stat;
    }

    private long longOf(Object value) {
        if (value == null) {
            return 0;
        }
        try {
            return Math.round(Double.parseDouble(value.toString()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ==================================================================
    // 手动操作
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> retry(Long recordId, String stage, Long operatorId) {
        WhCallRecord record = whCallRecordMapper.selectById(recordId);
        if (record == null) {
            throw new IllegalStateException("通话记录不存在");
        }
        WhPostcallTask task = findTask(recordId, stage);
        if (task == null) {
            return fail(4901, "该通话没有可重试的后处理任务");
        }
        if (STATUS_SUCCESS.equals(task.getStatus())) {
            return fail(4902, "该阶段已成功，无需重试");
        }
        if (STAGE_ASR.equals(task.getStage()) && !StringUtils.hasText(record.getRecordingUrl())) {
            return fail(4903, "该通话没有录音文件，无法转写");
        }
        task.setStatus(STATUS_PENDING);
        task.setRetryCount(0);
        task.setNextRetryTime(null);
        task.setErrorCode(null);
        task.setErrorMsg(null);
        task.setFinishTime(null);
        task.setStartTime(null);
        // 手动重试是新一轮执行：上一轮的耗时不能留到本次执行前展示
        task.setDurationMs(null);
        task.setTriggerSource("MANUAL");
        task.setOperatorId(operatorId);
        task.setUpdateTime(new Date());
        // 手动重试必须立刻可执行：next_retry_time / error_code 要显式写成 null
        saveTaskState(task, true);
        refreshRecordStatus(recordId, record.getTenantId());
        writeAudit("POSTCALL_RETRY", recordId, "手动重试后处理阶段 " + task.getStage());
        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("taskId", String.valueOf(task.getId()));
        result.put("stage", task.getStage());
        result.put("status", STATUS_PENDING);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> retryByTaskId(Long taskId, Long operatorId) {
        if (taskId == null) {
            return fail(4901, "任务不存在");
        }
        // 平台运维队列跨租户按任务id重试：先忽略租户查出任务，再绑定任务所属租户执行
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        WhPostcallTask task;
        TenantIgnoreContext.setIgnore(true);
        try {
            task = whPostcallTaskMapper.selectById(taskId);
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
            if (!ignoredBefore) {
                TenantIgnoreContext.clear();
            }
        }
        if (task == null) {
            return fail(4901, "任务不存在");
        }
        WhPlatformResolver.bind(task.getTenantId(), 0L);
        try {
            return retry(task.getCallRecordId(), task.getStage(), operatorId);
        } finally {
            WhPlatformResolver.clear();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> skip(Long recordId, String stage, String reason, Long operatorId) {
        if (!StringUtils.hasText(reason)) {
            return fail(4904, "请填写跳过原因");
        }
        WhCallRecord record = whCallRecordMapper.selectById(recordId);
        if (record == null) {
            throw new IllegalStateException("通话记录不存在");
        }
        WhPostcallTask task = findTask(recordId, stage);
        if (task == null) {
            return fail(4901, "该通话没有可跳过的后处理任务");
        }
        if (STATUS_SUCCESS.equals(task.getStatus())) {
            return fail(4902, "该阶段已成功，无需跳过");
        }
        task.setStatus(STATUS_SKIPPED);
        task.setErrorCode("MANUAL_SKIP");
        task.setErrorMsg(brief("手动跳过：" + reason));
        task.setNextRetryTime(null);
        task.setFinishTime(new Date());
        task.setOperatorId(operatorId);
        task.setUpdateTime(new Date());
        saveTaskState(task, false);
        refreshRecordStatus(recordId, record.getTenantId());
        writeAudit("POSTCALL_SKIP", recordId, "手动跳过后处理阶段 " + task.getStage() + "，原因：" + reason);
        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("taskId", String.valueOf(task.getId()));
        result.put("stage", task.getStage());
        result.put("status", STATUS_SKIPPED);
        return result;
    }

    private Map<String, Object> fail(int code, String message) {
        Map<String, Object> result = new LinkedHashMap<>(2);
        result.put("code", code);
        result.put("message", message);
        return result;
    }

    private WhPostcallTask findTask(Long recordId, String stage) {
        LambdaQueryWrapper<WhPostcallTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPostcallTask::getCallRecordId, recordId).eq(WhPostcallTask::getDeleteFlag, 0);
        if (StringUtils.hasText(stage)) {
            wrapper.eq(WhPostcallTask::getStage, stage);
        } else {
            // 未指定阶段时优先取失败/死信阶段
            wrapper.in(WhPostcallTask::getStatus, STATUS_FAILED, STATUS_DEAD);
        }
        wrapper.orderByDesc(WhPostcallTask::getId).last("limit 1");
        return whPostcallTaskMapper.selectOne(wrapper);
    }

    // ==================================================================
    // 补偿
    // ==================================================================

    @Override
    public int compensate() {
        int handled = 0;
        int timeoutMinutes = intConfig("postcall.running.timeoutMinutes", 30);
        Date threshold = new Date(System.currentTimeMillis() - timeoutMinutes * 60_000L);
        LambdaQueryWrapper<WhPostcallTask> runningWrapper = new LambdaQueryWrapper<>();
        runningWrapper.eq(WhPostcallTask::getStatus, STATUS_RUNNING)
                .eq(WhPostcallTask::getDeleteFlag, 0)
                .lt(WhPostcallTask::getStartTime, threshold);
        List<WhPostcallTask> running = whPostcallTaskMapper.selectList(runningWrapper);
        if (running != null) {
            for (WhPostcallTask task : running) {
                if (whPostcallTaskMapper.reclaimTimeout(task.getId(), threshold) > 0) {
                    StageResult timeout = StageResult.failed("TIMEOUT", "执行超时，已回收重试", true);
                    writeAttempt(task, STATUS_FAILED, timeout, 0);
                    refreshRecordStatus(task.getCallRecordId(), task.getTenantId());
                    handled++;
                }
            }
        }

        LambdaQueryWrapper<WhPostcallTask> failedWrapper = new LambdaQueryWrapper<>();
        failedWrapper.eq(WhPostcallTask::getStatus, STATUS_FAILED)
                .eq(WhPostcallTask::getDeleteFlag, 0)
                .isNotNull(WhPostcallTask::getNextRetryTime)
                .le(WhPostcallTask::getNextRetryTime, new Date());
        List<WhPostcallTask> due = whPostcallTaskMapper.selectList(failedWrapper);
        if (due != null) {
            for (WhPostcallTask task : due) {
                task.setStatus(STATUS_PENDING);
                task.setNextRetryTime(null);
                task.setTriggerSource("SCHEDULE");
                task.setUpdateTime(new Date());
                saveTaskState(task, false);
                handled++;
            }
        }
        return handled;
    }

    // ==================================================================
    // 配置
    // ==================================================================

    private static final String[][] CONFIG_ITEMS = {
            {"postcall.autoTranscribe", "true"},
            {"postcall.autoSummary", "true"},
            {"postcall.erpWriteback.enabled", "false"},
            {"postcall.erp.requireSummary", "true"},
            {"postcall.erp.pushRecording", "false"},
            {"postcall.maxRetry", "5"},
            {"postcall.asr.concurrency", "4"},
            {"postcall.ai.concurrency", "2"},
            {"postcall.onlyConnected", "true"},
            {"postcall.minDurationSec", "5"},
            {"postcall.running.timeoutMinutes", "30"}
    };

    @Override
    public Map<String, Object> config() {
        Map<String, Object> result = new LinkedHashMap<>();
        for (String[] item : CONFIG_ITEMS) {
            result.put(item[0], whPlatformResolver.config(item[0], item[1]));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveConfig(Map<String, Object> body) {
        if (body == null || body.isEmpty()) {
            return;
        }
        Long tenantId = whPlatformResolver.currentTenantId();
        Long effectiveTenant = tenantId == null ? 0L : tenantId;
        for (String[] item : CONFIG_ITEMS) {
            if (!body.containsKey(item[0])) {
                continue;
            }
            Object value = body.get(item[0]);
            String text = value == null ? item[1] : String.valueOf(value).trim();
            LambdaQueryWrapper<WhConfig> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhConfig::getConfigKey, item[0]).last("limit 1");
            WhConfig exist = whConfigMapper.selectOne(wrapper);
            if (exist == null) {
                WhConfig config = new WhConfig();
                config.setConfigKey(item[0]);
                config.setConfigValue(text);
                config.setTenantId(effectiveTenant);
                config.setUpdatedTime(new Date());
                whConfigMapper.insert(config);
            } else {
                exist.setConfigValue(text);
                exist.setUpdatedTime(new Date());
                whConfigMapper.updateById(exist);
            }
        }
        writeAudit("POSTCALL_CONFIG", null, "修改后处理配置：" + JSON.toJSONString(body));
    }

    // ==================================================================
    // 工具
    // ==================================================================

    private WhTranscript findTranscript(Long recordId) {
        LambdaQueryWrapper<WhTranscript> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhTranscript::getCallRecordId, recordId).eq(WhTranscript::getDeleteFlag, 0).last("limit 1");
        return whTranscriptMapper.selectOne(wrapper);
    }

    private String buildSummaryCode(WhCallRecord record) {
        Date base = record.getCallTime() == null ? new Date() : record.getCallTime();
        String idSuffix = record.getId() == null ? "0000" : String.valueOf(record.getId());
        idSuffix = idSuffix.length() > 4 ? idSuffix.substring(idSuffix.length() - 4) : idSuffix;
        return "SM-" + new SimpleDateFormat("yyyyMMdd").format(base) + "-" + idSuffix;
    }

    private String buildFallbackSummary(WhCallRecord record) {
        StringBuilder sb = new StringBuilder();
        sb.append("通话对象：").append(record.getTargetCompany() == null
                ? (record.getCalleeName() == null ? record.getCalleePhone() : record.getCalleeName())
                : record.getTargetCompany());
        sb.append("（").append(record.getCalleePhone() == null ? "" : record.getCalleePhone()).append("）\n");
        sb.append("关键信息：通话时长 ").append(record.getDurationSec() == null ? 0 : record.getDurationSec()).append(" 秒");
        String text = record.getTranscriptText();
        if (StringUtils.hasText(text)) {
            sb.append("；通话内容摘要：").append(text.length() > 200 ? text.substring(0, 200) + "..." : text);
        }
        sb.append("\n待办事项：按本次沟通结论跟进后续动作");
        return sb.toString();
    }

    private String md5(String text) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("MD5");
            byte[] bytes = digest.digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(32);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(text.hashCode());
        }
    }

    private String errorCodeOf(String stage) {
        if (STAGE_ASR.equals(stage)) {
            return "ASR_FAILED";
        }
        if (STAGE_SUMMARY.equals(stage)) {
            return "AI_FAILED";
        }
        return "ERP_FAILED";
    }

    private boolean boolConfig(String key, boolean defaultValue) {
        String value = whPlatformResolver.config(key, String.valueOf(defaultValue));
        return "true".equalsIgnoreCase(value == null ? "" : value.trim());
    }

    private int intConfig(String key, int defaultValue) {
        String value = whPlatformResolver.config(key, String.valueOf(defaultValue));
        try {
            return Integer.parseInt(value == null ? "" : value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private String brief(String message) {
        if (message == null) {
            return null;
        }
        return message.length() > 480 ? message.substring(0, 480) : message;
    }

    private void writeAudit(String bizType, Long bizId, String detail) {
        try {
            WhOperationAudit audit = new WhOperationAudit();
            audit.setBizType(bizType);
            audit.setBizId(bizId);
            audit.setActionDetail(detail);
            audit.setOperateTime(new Date());
            whOperationAuditMapper.insert(audit);
        } catch (Exception ignored) {
            // 审计失败不影响主流程
        }
    }

    /**
     * 阶段执行结果。
     */
    private static class StageResult {
        private final boolean success;
        private final boolean skipped;
        private final String errorCode;
        private final String errorMsg;
        private final boolean retryable;
        private final String outputJson;

        private StageResult(boolean success, boolean skipped, String errorCode, String errorMsg,
                            boolean retryable, String outputJson) {
            this.success = success;
            this.skipped = skipped;
            this.errorCode = errorCode;
            this.errorMsg = errorMsg;
            this.retryable = retryable;
            this.outputJson = outputJson;
        }

        private static StageResult ok(String outputJson) {
            return new StageResult(true, false, null, null, false, outputJson);
        }

        private static StageResult skipped(String errorCode, String errorMsg) {
            return new StageResult(false, true, errorCode, errorMsg, false, null);
        }

        private static StageResult failed(String errorCode, String errorMsg, boolean retryable) {
            return new StageResult(false, false, errorCode, errorMsg, retryable, null);
        }
    }
}
