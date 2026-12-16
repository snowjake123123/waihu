package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhBillingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * CDR 回调链路回归测试：幂等、录音空值保护、租户绑定、并发条件更新
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhCallCdrServiceImplTest {

    @Mock
    private WhCallRecordMapper whCallRecordMapper;

    @Mock
    private WhTranscriptMapper whTranscriptMapper;

    @Mock
    private WhCallTaskCustomerMapper whCallTaskCustomerMapper;

    @Mock
    private WhBillingService whBillingService;

    @Mock
    private WhPlatformResolver whPlatformResolver;

    @InjectMocks
    private WhCallCdrServiceImpl whCallCdrService;

    @BeforeEach
    void setUp() {
        lenient().when(whPlatformResolver.config(anyString(), anyString()))
                .thenAnswer(invocation -> invocation.getArgument(1));
        lenient().when(whCallRecordMapper.update(any(), any())).thenReturn(1);
    }

    @AfterEach
    void tearDown() {
        WhPlatformResolver.clear();
    }

    @Test
    @DisplayName("重复回调不重复计费、不重复写转写")
    void duplicateCallbackIsIgnored() {
        WhCallRecord record = record(1001L, 88L, "CONNECTED");
        record.setDurationSec(60);
        record.setCallEndTime(new Date());
        record.setRecordingUrl("http://recording/old.mp3");
        when(whCallRecordMapper.selectOne(any())).thenReturn(record);

        Map<String, Object> result = whCallCdrService.handleCallback(body("WH-DUP", 60, null, null));

        assertTrue((Boolean) result.get("duplicate"));
        verifyNoInteractions(whBillingService);
        verify(whCallRecordMapper, never()).update(any(), any());
        verify(whTranscriptMapper, never()).upsertPending(any(), any());
    }

    @Test
    @DisplayName("回调未带录音地址时不覆盖已有录音")
    void blankRecordingUrlDoesNotOverwriteExisting() {
        WhCallRecord record = record(1002L, 88L, "DIALING");
        record.setDurationSec(0);
        record.setRecordingUrl("http://recording/exist.mp3");
        when(whCallRecordMapper.selectOne(any())).thenReturn(record);
        when(whBillingService.settle(any(), anyString(), anyInt(), any(), any()))
                .thenReturn(new BigDecimal("0.45"));

        Map<String, Object> result = whCallCdrService.handleCallback(body("WH-BLANK", 30, "CONNECTED", ""));

        ArgumentCaptor<UpdateWrapper<WhCallRecord>> captor = ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(whCallRecordMapper).update(any(), captor.capture());
        UpdateWrapper<WhCallRecord> wrapper = captor.getValue();
        assertFalse(wrapper.getSqlSet().contains("recording_url"));
        assertEquals("CONNECTED", result.get("status"));
        assertEquals(30, result.get("durationSec"));
        assertFalse((Boolean) result.get("duplicate"));
    }

    @Test
    @DisplayName("首次回调补齐录音、落转写占位并携带记录租户 id")
    void callbackFillsRecordingAndBindsTenant() {
        WhCallRecord record = record(1003L, 88L, "DIALING");
        record.setCallerOrgId(9L);
        record.setDurationSec(0);
        when(whCallRecordMapper.selectOne(any())).thenReturn(record);
        when(whBillingService.settle(any(), anyString(), anyInt(), any(), any()))
                .thenReturn(new BigDecimal("0.90"));

        Map<String, Object> result = whCallCdrService.handleCallback(
                body("WH-NEW", 60, "ANSWERED", "http://recording/new.mp3"));

        assertEquals("CONNECTED", result.get("status"));
        assertEquals(true, result.get("recordingReceived"));
        verify(whBillingService).settle(any(), eq("CONNECTED"), eq(60), eq(88L), eq(9L));

        ArgumentCaptor<UpdateWrapper<WhCallRecord>> captor = ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(whCallRecordMapper).update(any(), captor.capture());
        UpdateWrapper<WhCallRecord> wrapper = captor.getValue();
        assertTrue(wrapper.getSqlSet().contains("recording_url"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("http://recording/new.mp3"));
        verify(whTranscriptMapper).deleteSoftDeleted(88L, 1003L);
        verify(whTranscriptMapper).upsertPending(88L, 1003L);
    }

    @Test
    @DisplayName("线路快照在回调中保留，条件更新不清空 line_id")
    void lineSnapshotSurvivesCallback() {
        WhCallRecord record = record(1009L, 88L, "DIALING");
        record.setLineId(500L);
        record.setLineCode("LINE-500");
        when(whCallRecordMapper.selectOne(any())).thenReturn(record);
        when(whBillingService.settle(any(), anyString(), anyInt(), any(), any()))
                .thenReturn(new BigDecimal("0.45"));

        whCallCdrService.handleCallback(body("WH-LINE", 45, "CONNECTED", null));

        ArgumentCaptor<WhCallRecord> billingCaptor = ArgumentCaptor.forClass(WhCallRecord.class);
        verify(whBillingService).settle(billingCaptor.capture(), eq("CONNECTED"), eq(45), eq(88L), any());
        assertEquals(500L, billingCaptor.getValue().getLineId());
        assertEquals("LINE-500", billingCaptor.getValue().getLineCode());

        ArgumentCaptor<UpdateWrapper<WhCallRecord>> updateCaptor = ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(whCallRecordMapper).update(any(), updateCaptor.capture());
        // 回调只更新状态/时长/费用等字段，线路快照保持发起时的值
        assertFalse(updateCaptor.getValue().getSqlSet().contains("line_id"));
        assertFalse(updateCaptor.getValue().getSqlSet().contains("line_code"));
    }

    @Test
    @DisplayName("记录缺少租户信息时拒绝回调，避免写入无主数据")
    void callbackRejectsRecordWithoutTenant() {
        WhCallRecord record = record(1004L, null, "DIALING");
        when(whCallRecordMapper.selectOne(any())).thenReturn(record);

        assertThrows(IllegalStateException.class,
                () -> whCallCdrService.handleCallback(body("WH-NO-TENANT", 10, "CONNECTED", null)));
        verifyNoInteractions(whBillingService);
    }

    @Test
    @DisplayName("无法匹配通话记录时返回参数错误")
    void callbackRejectsUnknownCall() {
        when(whCallRecordMapper.selectOne(any())).thenReturn(null);

        assertThrows(IllegalArgumentException.class,
                () -> whCallCdrService.handleCallback(body("WH-UNKNOWN", 0, null, null)));
    }

    @Test
    @DisplayName("条件更新冲突时抛错回滚，由线路侧重试")
    void callbackFailsWhenConditionalUpdateMisses() {
        WhCallRecord record = record(1005L, 88L, "DIALING");
        when(whCallRecordMapper.selectOne(any())).thenReturn(record);
        when(whBillingService.settle(any(), anyString(), anyInt(), any(), any()))
                .thenReturn(new BigDecimal("0.15"));
        when(whCallRecordMapper.update(any(), any())).thenReturn(0);

        assertThrows(IllegalStateException.class,
                () -> whCallCdrService.handleCallback(body("WH-RACE", 60, "CONNECTED", null)));
    }

    @Test
    @DisplayName("NOT_CONNECTED 状态不触发计费")
    void nonConnectedStatusIsNotBilled() {
        WhCallRecord record = record(1006L, 88L, "DIALING");
        when(whCallRecordMapper.selectOne(any())).thenReturn(record);

        Map<String, Object> result = whCallCdrService.handleCallback(body("WH-NOANSWER", 10, "NO_ANSWER", null));

        assertEquals("NO_ANSWER", result.get("status"));
        verify(whBillingService).settle(any(), eq("NO_ANSWER"), eq(10), eq(88L), any());
    }

    @Test
    @DisplayName("先 NO_ANSWER 后 CONNECTED：同长度也要升级状态并补计费")
    void connectedCallbackUpgradesNoAnswerRecord() {
        WhCallRecord record = record(1007L, 88L, "NO_ANSWER");
        record.setDurationSec(60);
        record.setCallEndTime(new Date());
        when(whCallRecordMapper.selectOne(any())).thenReturn(record);
        when(whBillingService.settle(any(), anyString(), anyInt(), any(), any()))
                .thenReturn(new BigDecimal("0.15"));

        Map<String, Object> result = whCallCdrService.handleCallback(body("WH-UPGRADE", 60, "CONNECTED", null));

        assertEquals("CONNECTED", result.get("status"));
        assertFalse((Boolean) result.get("duplicate"));
        verify(whBillingService).settle(any(), eq("CONNECTED"), eq(60), eq(88L), any());
    }

    @Test
    @DisplayName("F3：CDR 时长按接通时刻回写 answer_time，无接通信号时的含振铃估算时长被替换")
    void cdrBackfillsAnswerTimeAndDropsRingingEstimate() {
        // 手工挂断时没有接通信号：先按发起时间估算出 90 秒（含振铃），answer_time 为空
        WhCallRecord record = record(1008L, 88L, "CONNECTED");
        record.setCallTime(new Date(System.currentTimeMillis() - 120_000L));
        record.setDurationSec(90);
        record.setAnswerTime(null);
        when(whCallRecordMapper.selectOne(any())).thenReturn(record);
        when(whBillingService.settle(any(), anyString(), anyInt(), any(), any()))
                .thenReturn(new BigDecimal("0.30"));

        whCallCdrService.handleCallback(body("WH-ANSWER", 60, "CONNECTED", null));

        // 平台话单 60 秒 = 接通后的通话时长，振铃 30 秒不计费，时长按 60 秒计
        verify(whBillingService).settle(any(), eq("CONNECTED"), eq(60), eq(88L), any());
        ArgumentCaptor<WhCallRecord> billingCaptor = ArgumentCaptor.forClass(WhCallRecord.class);
        verify(whBillingService).settle(billingCaptor.capture(), anyString(), anyInt(), any(), any());
        assertNotNull(billingCaptor.getValue().getAnswerTime(), "CDR 到达后必须回写接通时间");
        long answerOffset = billingCaptor.getValue().getAnswerTime().getTime()
                - billingCaptor.getValue().getCallTime().getTime();
        assertEquals(60_000L, answerOffset, 2_000L);

        ArgumentCaptor<UpdateWrapper<WhCallRecord>> captor = ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(whCallRecordMapper).update(any(), captor.capture());
        assertTrue(captor.getValue().getSqlSet().contains("answer_time"));
    }

    @Test
    @DisplayName("F3：已有 answer_time 不被 CDR 覆盖，时长只向上补差")
    void cdrKeepsExistingAnswerTime() {
        WhCallRecord record = record(1010L, 88L, "CONNECTED");
        record.setCallTime(new Date(System.currentTimeMillis() - 120_000L));
        record.setAnswerTime(new Date(System.currentTimeMillis() - 60_000L));
        record.setDurationSec(60);
        record.setCallEndTime(new Date());
        when(whCallRecordMapper.selectOne(any())).thenReturn(record);
        when(whBillingService.settle(any(), anyString(), anyInt(), any(), any()))
                .thenReturn(new BigDecimal("0.30"));

        whCallCdrService.handleCallback(body("WH-KEEP", 80, "CONNECTED", null));

        verify(whBillingService).settle(any(), eq("CONNECTED"), eq(80), eq(88L), any());
        ArgumentCaptor<UpdateWrapper<WhCallRecord>> captor = ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(whCallRecordMapper).update(any(), captor.capture());
        assertFalse(captor.getValue().getSqlSet().contains("answer_time"));
    }

    private WhCallRecord record(Long id, Long tenantId, String status) {
        WhCallRecord record = new WhCallRecord();
        record.setId(id);
        record.setTenantId(tenantId);
        record.setCallNo("WH-TEST-" + id);
        record.setCallTime(new Date());
        record.setStatus(status);
        record.setDurationSec(0);
        record.setFee(BigDecimal.ZERO);
        return record;
    }

    private Map<String, Object> body(String callNo, Integer duration, String status, String recordingUrl) {
        Map<String, Object> body = new HashMap<>(8);
        body.put("callNo", callNo);
        body.put("duration", duration);
        if (status != null) {
            body.put("status", status);
        }
        if (recordingUrl != null) {
            body.put("recordingUrl", recordingUrl);
        }
        return body;
    }
}
