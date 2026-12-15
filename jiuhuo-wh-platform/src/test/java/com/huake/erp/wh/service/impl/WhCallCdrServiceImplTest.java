package com.huake.erp.wh.service.impl;

import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhTranscript;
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
 * CDR 回调链路回归测试：幂等、录音空值保护、租户绑定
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
        // 保存期配置读取回落到默认值
        lenient().when(whPlatformResolver.config(anyString(), anyString()))
                .thenAnswer(invocation -> invocation.getArgument(1));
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
        verify(whCallRecordMapper, never()).updateById(any(WhCallRecord.class));
        verify(whTranscriptMapper, never()).insert(any(WhTranscript.class));
    }

    @Test
    @DisplayName("回调未带录音地址时不覆盖已有录音")
    void blankRecordingUrlDoesNotOverwriteExisting() {
        WhCallRecord record = record(1002L, 88L, "DIALING");
        record.setDurationSec(0);
        record.setRecordingUrl("http://recording/exist.mp3");
        when(whCallRecordMapper.selectOne(any())).thenReturn(record);
        when(whBillingService.charge(any(), anyInt(), any(), any())).thenReturn(new BigDecimal("0.45"));
        when(whTranscriptMapper.selectOne(any())).thenReturn(new WhTranscript());

        Map<String, Object> result = whCallCdrService.handleCallback(body("WH-BLANK", 30, "CONNECTED", ""));

        ArgumentCaptor<WhCallRecord> captor = ArgumentCaptor.forClass(WhCallRecord.class);
        verify(whCallRecordMapper).updateById(captor.capture());
        WhCallRecord updated = captor.getValue();
        assertEquals("http://recording/exist.mp3", updated.getRecordingUrl());
        assertEquals("CONNECTED", updated.getStatus());
        assertEquals(30, updated.getDurationSec());
        assertNotNull(updated.getCallEndTime());
        assertFalse((Boolean) result.get("duplicate"));
    }

    @Test
    @DisplayName("首次回调补齐录音、落转写占位并携带记录租户 id")
    void callbackFillsRecordingAndBindsTenant() {
        WhCallRecord record = record(1003L, 88L, "DIALING");
        record.setCallerOrgId(9L);
        record.setDurationSec(0);
        when(whCallRecordMapper.selectOne(any())).thenReturn(record);
        when(whBillingService.charge(any(), anyInt(), any(), any())).thenReturn(new BigDecimal("0.90"));
        when(whTranscriptMapper.selectOne(any())).thenReturn(null);

        Map<String, Object> result = whCallCdrService.handleCallback(
                body("WH-NEW", 60, "ANSWERED", "http://recording/new.mp3"));

        assertEquals("CONNECTED", result.get("status"));
        assertEquals(true, result.get("recordingReceived"));
        verify(whBillingService).charge(any(), eq(60), eq(88L), eq(9L));

        ArgumentCaptor<WhTranscript> transcriptCaptor = ArgumentCaptor.forClass(WhTranscript.class);
        verify(whTranscriptMapper).insert(transcriptCaptor.capture());
        WhTranscript transcript = transcriptCaptor.getValue();
        assertEquals(88L, transcript.getTenantId());
        assertEquals(1003L, transcript.getCallRecordId());
        assertEquals("PENDING", transcript.getStatus());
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
