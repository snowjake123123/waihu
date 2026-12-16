package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huake.erp.wh.ai.WhAsrClient;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.dao.mapper.WhErpWritebackLogMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhPostcallAttemptMapper;
import com.huake.erp.wh.dao.mapper.WhPostcallTaskMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhPostcallAttempt;
import com.huake.erp.wh.entity.WhPostcallTask;
import com.huake.erp.wh.entity.WhTranscript;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhAiAnalysisService;
import com.huake.erp.wh.support.WhErpWritebackClient;
import com.huake.erp.wh.support.WhRecordingLocalizer;
import com.huake.erp.wh.support.WhRecordingStore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 后处理流水线回归测试：状态机、退避、幂等、回收、手动操作。
 *
 * <p>统一让配置读取回落到调用方默认值，避免每个用例都逐项 stub 开关。</p>
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WhPostcallServiceImplTest {

    @Mock
    private WhPostcallTaskMapper whPostcallTaskMapper;

    @Mock
    private WhPostcallAttemptMapper whPostcallAttemptMapper;

    @Mock
    private WhErpWritebackLogMapper whErpWritebackLogMapper;

    @Mock
    private WhCallRecordMapper whCallRecordMapper;

    @Mock
    private WhTranscriptMapper whTranscriptMapper;

    @Mock
    private WhConfigMapper whConfigMapper;

    @Mock
    private WhOperationAuditMapper whOperationAuditMapper;

    @Mock
    private WhAsrClient whAsrClient;

    @Mock
    private WhAiAnalysisService whAiAnalysisService;

    @Mock
    private WhRecordingStore whRecordingStore;

    @Mock
    private WhRecordingLocalizer whRecordingLocalizer;

    @Mock
    private WhErpWritebackClient whErpWritebackClient;

    @Mock
    private WhPlatformResolver whPlatformResolver;

    @InjectMocks
    private WhPostcallServiceImpl whPostcallService;

    /**
     * LambdaUpdateWrapper 的 set() 是即时解析列名的，纯单测没有 MyBatis 容器，需要手动注册表元数据。
     */
    @BeforeAll
    static void initTableInfo() {
        if (TableInfoHelper.getTableInfo(WhPostcallTask.class) == null) {
            TableInfoHelper.initTableInfo(
                    new org.apache.ibatis.builder.MapperBuilderAssistant(new MybatisConfiguration(), ""),
                    WhPostcallTask.class);
        }
    }

    private void defaultConfig() {
        // 不显式配置时一律使用代码默认值（autoTranscribe=true / erp=false 等）
        when(whPlatformResolver.config(anyString(), anyString()))
                .thenAnswer(invocation -> invocation.getArgument(1));
    }

    @Test
    @DisplayName("C1/C2：已接通且有录音的 CDR 只入队一条 ASR 任务，重复入队不新增")
    void enqueueIsIdempotent() {
        defaultConfig();
        when(whPostcallTaskMapper.insertIgnore(any(WhPostcallTask.class))).thenReturn(1, 0);
        when(whCallRecordMapper.update(any(), any())).thenReturn(1);

        WhCallRecord record = record(1001L, "CONNECTED", 30, "https://cdn/a.mp3");
        int first = whPostcallService.enqueueForRecord(record, "CALLBACK", null);
        int second = whPostcallService.enqueueForRecord(record, "CALLBACK", null);

        assertEquals(1, first);
        assertEquals(0, second);
        ArgumentCaptor<WhPostcallTask> captor = ArgumentCaptor.forClass(WhPostcallTask.class);
        verify(whPostcallTaskMapper, org.mockito.Mockito.times(2)).insertIgnore(captor.capture());
        WhPostcallTask task = captor.getAllValues().get(0);
        assertEquals("ASR", task.getStage());
        assertEquals("PENDING", task.getStatus());
        assertEquals("1001:ASR", task.getIdemKey());
        assertEquals(0, task.getRetryCount());
    }

    @Test
    @DisplayName("C3：onlyConnected=true 时未接通话单不入队，直接置汇总状态")
    void notConnectedSkips() {
        defaultConfig();
        WhCallRecord record = record(1002L, "NO_ANSWER", 0, null);

        int created = whPostcallService.enqueueForRecord(record, "CALLBACK", null);

        assertEquals(0, created);
        verify(whPostcallTaskMapper, never()).insertIgnore(any(WhPostcallTask.class));
        verify(whCallRecordMapper).update(any(), any());
    }

    @Test
    @DisplayName("无录音：生成 SKIPPED(RECORDING_UNAVAILABLE) 任务，不进入重试")
    void noRecordingCreatesSkippedTask() {
        defaultConfig();
        when(whPostcallTaskMapper.insertIgnore(any(WhPostcallTask.class))).thenReturn(1);
        when(whCallRecordMapper.update(any(), any())).thenReturn(1);

        whPostcallService.enqueueForRecord(record(1003L, "CONNECTED", 30, null), "CALLBACK", null);

        ArgumentCaptor<WhPostcallTask> captor = ArgumentCaptor.forClass(WhPostcallTask.class);
        verify(whPostcallTaskMapper).insertIgnore(captor.capture());
        assertEquals("SKIPPED", captor.getValue().getStatus());
        assertEquals("RECORDING_UNAVAILABLE", captor.getValue().getErrorCode());
    }

    @Test
    @DisplayName("ASR 成功：转写落 DONE，并挂起 SUMMARY 任务")
    void asrSuccessCreatesSummary() throws Exception {
        defaultConfig();
        WhCallRecord record = record(1004L, "CONNECTED", 30, "local:1004/a.mp3");
        when(whCallRecordMapper.selectById(1004L)).thenReturn(record);
        when(whCallRecordMapper.updateById(any(WhCallRecord.class))).thenReturn(1);
        when(whPostcallTaskMapper.claim(10L)).thenReturn(1);
        when(whPostcallTaskMapper.insertIgnore(any(WhPostcallTask.class))).thenReturn(1);
        when(whPostcallTaskMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(whRecordingLocalizer.isLocal(anyString())).thenReturn(true);
        when(whRecordingStore.keyOf(anyString())).thenReturn("1004/a.mp3");
        when(whRecordingStore.read("1004/a.mp3")).thenReturn(new byte[]{1, 2, 3});
        when(whRecordingStore.mimeType(anyString())).thenReturn("audio/mpeg");
        when(whAsrClient.available()).thenReturn(true);
        when(whAsrClient.transcribe(any(), anyString())).thenReturn("客户询问运费");
        when(whAsrClient.model()).thenReturn("qwen3-asr-flash");
        when(whTranscriptMapper.selectOne(any())).thenReturn(null);
        when(whTranscriptMapper.insert(any(WhTranscript.class))).thenReturn(1);

        boolean executed = whPostcallService.executeTask(task(10L, 1004L, "ASR"));

        assertTrue(executed);
        ArgumentCaptor<WhTranscript> transcriptCaptor = ArgumentCaptor.forClass(WhTranscript.class);
        verify(whTranscriptMapper).insert(transcriptCaptor.capture());
        assertEquals("DONE", transcriptCaptor.getValue().getStatus());
        assertEquals("AUTO_PIPELINE", transcriptCaptor.getValue().getSource());
        assertEquals("客户询问运费", transcriptCaptor.getValue().getFullText());

        ArgumentCaptor<WhPostcallTask> taskCaptor = ArgumentCaptor.forClass(WhPostcallTask.class);
        verify(whPostcallTaskMapper, org.mockito.Mockito.atLeastOnce()).insertIgnore(taskCaptor.capture());
        WhPostcallTask summary = taskCaptor.getAllValues().stream()
                .filter(t -> "SUMMARY".equals(t.getStage())).findFirst().orElse(null);
        assertNotNull(summary);
        assertEquals("PENDING", summary.getStatus());
    }

    @Test
    @DisplayName("C4：ASR 失败按 1m 退避，重试计数 +1")
    void asrFailureBacksOffOneMinute() throws Exception {
        defaultConfig();
        WhCallRecord record = record(1005L, "CONNECTED", 30, "local:1005/a.mp3");
        when(whCallRecordMapper.selectById(1005L)).thenReturn(record);
        when(whPostcallTaskMapper.claim(11L)).thenReturn(1);
        when(whPostcallTaskMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(whRecordingLocalizer.isLocal(anyString())).thenReturn(true);
        when(whRecordingStore.keyOf(anyString())).thenReturn("1005/a.mp3");
        when(whRecordingStore.read(anyString())).thenReturn(new byte[]{1});
        when(whRecordingStore.mimeType(anyString())).thenReturn("audio/mpeg");
        when(whAsrClient.available()).thenReturn(true);
        when(whAsrClient.transcribe(any(), anyString())).thenThrow(new IllegalStateException("timeout"));
        when(whTranscriptMapper.selectOne(any())).thenReturn(null);
        when(whTranscriptMapper.insert(any(WhTranscript.class))).thenReturn(1);

        whPostcallService.executeTask(task(11L, 1005L, "ASR"));

        LambdaUpdateWrapper<WhPostcallTask> saved = captureTaskUpdate();
        assertEquals("FAILED", setValue(saved, "status"));
        assertEquals("ASR_FAILED", setValue(saved, "error_code"));
        assertEquals(1, ((Number) setValue(saved, "retry_count")).intValue());
        Object nextRetry = setValue(saved, "next_retry_time");
        assertNotNull(nextRetry);
        long delta = ((Date) nextRetry).getTime() - System.currentTimeMillis();
        assertTrue(delta > 50_000 && delta <= 61_000, "首次重试应约为 1 分钟后，实际 " + delta + "ms");
    }

    @Test
    @DisplayName("C4：超过最大重试次数置 DEAD")
    void exceedingMaxRetryBecomesDead() throws Exception {
        defaultConfig();
        WhCallRecord record = record(1006L, "CONNECTED", 30, "local:1006/a.mp3");
        when(whCallRecordMapper.selectById(1006L)).thenReturn(record);
        when(whPostcallTaskMapper.claim(12L)).thenReturn(1);
        when(whPostcallTaskMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(whRecordingLocalizer.isLocal(anyString())).thenReturn(true);
        when(whRecordingStore.keyOf(anyString())).thenReturn("1006/a.mp3");
        when(whRecordingStore.read(anyString())).thenReturn(new byte[]{1});
        when(whRecordingStore.mimeType(anyString())).thenReturn("audio/mpeg");
        when(whAsrClient.available()).thenReturn(true);
        when(whAsrClient.transcribe(any(), anyString())).thenThrow(new IllegalStateException("timeout"));
        when(whTranscriptMapper.selectOne(any())).thenReturn(null);
        when(whTranscriptMapper.insert(any(WhTranscript.class))).thenReturn(1);

        WhPostcallTask task = task(12L, 1006L, "ASR");
        task.setRetryCount(5);
        task.setMaxRetry(5);
        whPostcallService.executeTask(task);

        LambdaUpdateWrapper<WhPostcallTask> saved = captureTaskUpdate();
        assertEquals("DEAD", setValue(saved, "status"));
        assertNull(setValue(saved, "next_retry_time"));
    }

    @Test
    @DisplayName("不可重试错误（未配置 ASR）直接终态，不占用重试次数")
    void nonRetryableErrorStopsImmediately() {
        defaultConfig();
        WhCallRecord record = record(1007L, "CONNECTED", 30, "local:1007/a.mp3");
        when(whCallRecordMapper.selectById(1007L)).thenReturn(record);
        when(whPostcallTaskMapper.claim(13L)).thenReturn(1);
        when(whPostcallTaskMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(whRecordingLocalizer.isLocal(anyString())).thenReturn(true);
        when(whRecordingStore.keyOf(anyString())).thenReturn("1007/a.mp3");
        when(whAsrClient.available()).thenReturn(false);
        when(whTranscriptMapper.selectOne(any())).thenReturn(null);
        when(whTranscriptMapper.insert(any(WhTranscript.class))).thenReturn(1);

        whPostcallService.executeTask(task(13L, 1007L, "ASR"));

        LambdaUpdateWrapper<WhPostcallTask> saved = captureTaskUpdate();
        assertEquals("FAILED", setValue(saved, "status"));
        assertEquals("ASR_UNAVAILABLE", setValue(saved, "error_code"));
        assertNull(setValue(saved, "next_retry_time"));
    }

    @Test
    @DisplayName("ERP 写回默认关闭：不调用外部接口，任务记为 SKIPPED")
    void erpDisabledSkips() {
        defaultConfig();
        when(whErpWritebackClient.enabled()).thenReturn(false);
        when(whPostcallTaskMapper.claim(14L)).thenReturn(1);
        when(whPostcallTaskMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(whCallRecordMapper.selectById(1008L)).thenReturn(record(1008L, "CONNECTED", 30, "local:x"));

        whPostcallService.executeTask(task(14L, 1008L, "ERP_WRITEBACK"));

        verify(whErpWritebackClient, never()).push(anyString(), anyString());
        LambdaUpdateWrapper<WhPostcallTask> saved = captureTaskUpdate();
        assertEquals("SKIPPED", setValue(saved, "status"));
        assertEquals("ERP_DISABLED", setValue(saved, "error_code"));
    }

    @Test
    @DisplayName("抢占失败（已被其它实例执行）时不重复执行")
    void claimConflictDoesNotExecute() {
        when(whPostcallTaskMapper.claim(15L)).thenReturn(0);

        boolean executed = whPostcallService.executeTask(task(15L, 1009L, "ASR"));

        assertEquals(false, executed);
        verify(whCallRecordMapper, never()).selectById(anyLong());
    }

    @Test
    @DisplayName("C6：RUNNING 超时回收为 PENDING 并记录 TIMEOUT")
    void compensateReclaimsRunningTimeout() {
        defaultConfig();
        WhPostcallTask running = task(16L, 1010L, "ASR");
        running.setStatus("RUNNING");
        when(whPostcallTaskMapper.selectList(any())).thenReturn(Collections.singletonList(running), Collections.emptyList());
        when(whPostcallTaskMapper.reclaimTimeout(eq(16L), any())).thenReturn(1);
        when(whCallRecordMapper.update(any(), any())).thenReturn(1);

        int handled = whPostcallService.compensate();

        assertEquals(1, handled);
        verify(whPostcallTaskMapper).reclaimTimeout(eq(16L), any());
        ArgumentCaptor<WhPostcallAttempt> captor = ArgumentCaptor.forClass(WhPostcallAttempt.class);
        verify(whPostcallAttemptMapper).insert(captor.capture());
        assertEquals("TIMEOUT", captor.getValue().getErrorCode());
    }

    @Test
    @DisplayName("FAILED 到点后补偿扫描重置为 PENDING")
    void compensateResetsDueFailedTask() {
        defaultConfig();
        when(whPostcallTaskMapper.selectList(any())).thenReturn(Collections.emptyList(),
                Collections.singletonList(task(17L, 1011L, "ASR")));

        int handled = whPostcallService.compensate();

        assertEquals(1, handled);
        LambdaUpdateWrapper<WhPostcallTask> saved = captureTaskUpdate();
        assertEquals("PENDING", setValue(saved, "status"));
        assertNull(setValue(saved, "next_retry_time"));
    }

    @Test
    @DisplayName("手动重试：SUCCESS 阶段返回 4902")
    void retrySuccessStageRejected() {
        WhCallRecord record = record(1012L, "CONNECTED", 30, "local:x");
        when(whCallRecordMapper.selectById(1012L)).thenReturn(record);
        WhPostcallTask success = task(18L, 1012L, "ASR");
        success.setStatus("SUCCESS");
        when(whPostcallTaskMapper.selectOne(any())).thenReturn(success);

        Map<String, Object> result = whPostcallService.retry(1012L, "ASR", 1L);

        assertEquals(4902, result.get("code"));
    }

    @Test
    @DisplayName("手动跳过：写 SKIPPED 与审计")
    void skipWritesAudit() {
        WhCallRecord record = record(1013L, "CONNECTED", 30, "local:x");
        when(whCallRecordMapper.selectById(1013L)).thenReturn(record);
        WhPostcallTask failed = task(19L, 1013L, "ERP_WRITEBACK");
        failed.setStatus("FAILED");
        when(whPostcallTaskMapper.selectOne(any())).thenReturn(failed);
        when(whCallRecordMapper.update(any(), any())).thenReturn(1);

        Map<String, Object> result = whPostcallService.skip(1013L, "ERP_WRITEBACK", "ERP 未上线", 9L);

        assertEquals("SKIPPED", result.get("status"));
        LambdaUpdateWrapper<WhPostcallTask> saved = captureTaskUpdate();
        assertEquals("SKIPPED", setValue(saved, "status"));
        assertEquals("MANUAL_SKIP", setValue(saved, "error_code"));
        assertNull(setValue(saved, "next_retry_time"));
        assertEquals(9L, ((Number) setValue(saved, "operator_id")).longValue());
        verify(whOperationAuditMapper).insert(any(com.huake.erp.wh.entity.WhOperationAudit.class));
    }

    @Test
    @DisplayName("F1：手动重试清空 next_retry_time / error_code / 起止时间，立即可被调度")
    void manualRetryClearsBackoff() {
        WhCallRecord record = record(1020L, "CONNECTED", 30, "local:x");
        when(whCallRecordMapper.selectById(1020L)).thenReturn(record);
        WhPostcallTask failed = task(20L, 1020L, "ASR");
        failed.setStatus("FAILED");
        failed.setRetryCount(3);
        failed.setNextRetryTime(new Date(System.currentTimeMillis() + 6 * 3600_000L));
        failed.setErrorCode("ASR_FAILED");
        failed.setErrorMsg("timeout");
        failed.setStartTime(new Date());
        failed.setFinishTime(new Date());
        when(whPostcallTaskMapper.selectOne(any())).thenReturn(failed);

        Map<String, Object> result = whPostcallService.retry(1020L, "ASR", 9L);

        assertEquals("PENDING", result.get("status"));
        LambdaUpdateWrapper<WhPostcallTask> saved = captureTaskUpdate();
        assertEquals("PENDING", setValue(saved, "status"));
        assertEquals(0, ((Number) setValue(saved, "retry_count")).intValue());
        assertNull(setValue(saved, "next_retry_time"));
        assertNull(setValue(saved, "error_code"));
        assertNull(setValue(saved, "error_msg"));
        assertNull(setValue(saved, "start_time"));
        assertNull(setValue(saved, "finish_time"));
        assertEquals("MANUAL", setValue(saved, "trigger_source"));
    }

    @Test
    @DisplayName("F1：ERP 不可重试拒绝直接终态，清空重试时间且不再生成后续任务")
    void erpRejectedStopsWithoutRequeue() {
        defaultConfig();
        WhCallRecord record = record(1021L, "CONNECTED", 30, "local:x");
        record.setTargetType("CUSTOMER");
        record.setTargetId(9001L);
        record.setSummaryText("客户要求改天再联系");
        when(whCallRecordMapper.selectById(1021L)).thenReturn(record);
        when(whPostcallTaskMapper.claim(21L)).thenReturn(1);
        when(whErpWritebackClient.enabled()).thenReturn(true);
        when(whErpWritebackLogMapper.selectByHash(anyLong(), anyLong(), anyString())).thenReturn(null);
        when(whErpWritebackClient.push(anyString(), anyString()))
                .thenReturn(new WhErpWritebackClient.PushResult(false, false, 422, "字段校验失败"));

        whPostcallService.executeTask(task(21L, 1021L, "ERP_WRITEBACK"));

        LambdaUpdateWrapper<WhPostcallTask> saved = captureTaskUpdate();
        assertEquals("FAILED", setValue(saved, "status"));
        assertEquals("ERP_REJECTED", setValue(saved, "error_code"));
        assertNull(setValue(saved, "next_retry_time"));
        verify(whPostcallTaskMapper, never()).insertIgnore(any(WhPostcallTask.class));
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<WhPostcallTask> captureTaskUpdate() {
        ArgumentCaptor<LambdaUpdateWrapper<WhPostcallTask>> captor =
                (ArgumentCaptor<LambdaUpdateWrapper<WhPostcallTask>>) (ArgumentCaptor<?>)
                        ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(whPostcallTaskMapper).update(isNull(), captor.capture());
        return captor.getValue();
    }

    /**
     * 从 UpdateWrapper 的 SET 片段里取列值，用来断言 null 也被显式写入。
     */
    private static Object setValue(LambdaUpdateWrapper<WhPostcallTask> wrapper, String column) {
        String sqlSet = wrapper.getSqlSet();
        for (String segment : sqlSet.split(",")) {
            String item = segment.trim();
            if (!item.startsWith(column + "=")) {
                continue;
            }
            int from = item.indexOf("paramNameValuePairs.") + "paramNameValuePairs.".length();
            String paramName = item.substring(from, item.indexOf('}', from));
            assertTrue(wrapper.getParamNameValuePairs().containsKey(paramName), "列 " + column + " 未带上参数");
            return wrapper.getParamNameValuePairs().get(paramName);
        }
        throw new AssertionError("未显式 set 列 " + column + "，sqlSet=" + sqlSet);
    }

    private WhCallRecord record(Long id, String status, int duration, String recordingUrl) {
        WhCallRecord record = new WhCallRecord();
        record.setId(id);
        record.setTenantId(88L);
        record.setCallNo("WH-" + id);
        record.setCallTime(new java.util.Date());
        record.setStatus(status);
        record.setDurationSec(duration);
        record.setRecordingUrl(recordingUrl);
        record.setFee(BigDecimal.ZERO);
        record.setDeleteFlag(0);
        return record;
    }

    private WhPostcallTask task(Long id, Long recordId, String stage) {
        WhPostcallTask task = new WhPostcallTask();
        task.setId(id);
        task.setTenantId(88L);
        task.setCallRecordId(recordId);
        task.setStage(stage);
        task.setStatus("PENDING");
        task.setRetryCount(0);
        task.setMaxRetry(5);
        task.setIdemKey(recordId + ":" + stage);
        task.setDeleteFlag(0);
        return task;
    }
}
