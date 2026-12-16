package com.huake.erp.wh.controller;

import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.auth.WhAdminGuard;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskMapper;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhPhoneAuth;
import com.huake.erp.wh.entity.WhSeat;
import com.huake.erp.wh.entity.WhSeatState;
import com.huake.erp.wh.platform.WhPlatformFactory;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhBillingService;
import com.huake.erp.wh.service.WhLineRoutingService;
import com.huake.erp.wh.service.WhPostcallService;
import com.huake.erp.wh.service.WhRestrictedPhoneService;
import com.huake.erp.wh.service.WhSeatService;
import com.huake.erp.wh.support.WhCallNoGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 挂断接口防篡改：不采信客户端时长、非法状态拒绝、重复挂断幂等、非本人拒绝
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhCallControllerEndTest {

    @Mock
    private WhCallNoGenerator whCallNoGenerator;

    @Mock
    private WhCallRecordMapper whCallRecordMapper;

    @Mock
    private WhPhoneAuthMapper whPhoneAuthMapper;

    @Mock
    private WhConfigMapper whConfigMapper;

    @Mock
    private WhTranscriptMapper whTranscriptMapper;

    @Mock
    private WhCallTaskCustomerMapper whCallTaskCustomerMapper;

    @Mock
    private WhCallTaskMapper whCallTaskMapper;

    @Mock
    private WhSeatService whSeatService;

    @Mock
    private WhPlatformFactory whPlatformFactory;

    @Mock
    private WhPlatformResolver whPlatformResolver;

    @Mock
    private WhBillingService whBillingService;

    @Mock
    private WhLineRoutingService whLineRoutingService;

    @Mock
    private WhRestrictedPhoneService whRestrictedPhoneService;

    @Mock
    private WhPostcallService whPostcallService;

    @Mock
    private WhAdminGuard whAdminGuard;

    @InjectMocks
    private WhCallController whCallController;

    @BeforeEach
    void setUp() {
        SecurityUserInfo user = new SecurityUserInfo();
        user.setUserId(7L);
        user.setTenantId(88L);
        user.setRealName("张三");
        SecurityUtil.setUser(user);

        lenient().when(whPlatformResolver.config(anyString(), anyString()))
                .thenAnswer(invocation -> invocation.getArgument(1));
        lenient().when(whBillingService.settle(any(), anyString(), anyInt(), any(), any()))
                .thenReturn(new BigDecimal("0.30"));
        lenient().when(whCallTaskCustomerMapper.selectList(any())).thenReturn(Collections.emptyList());
        lenient().when(whSeatService.findByUserId(anyLong())).thenReturn(null);
        lenient().when(whAdminGuard.isPlatformAdmin()).thenReturn(false);
    }

    @AfterEach
    void tearDown() {
        SecurityUtil.clear();
    }

    @Test
    @DisplayName("Q2：小休中发起外呼必须拒绝 4803，且不触发状态流转")
    void dialRejectedWhenSeatOnBreak() {
        WhPhoneAuth auth = new WhPhoneAuth();
        auth.setDisplayPhone("13800000001");
        auth.setAuthStatus(1);
        when(whPhoneAuthMapper.selectOne(any())).thenReturn(auth);
        WhSeat seat = new WhSeat();
        seat.setId(1001L);
        seat.setStatus("ENABLED");
        seat.setMaxConcurrent(1);
        when(whSeatService.findByUserId(7L)).thenReturn(seat);
        WhSeatState state = new WhSeatState();
        state.setState("BREAK");
        state.setConcurrencyUsed(0);
        when(whSeatService.getState(1001L)).thenReturn(state);

        BaseResult<Map<String, Object>> result = whCallController.start(new HashMap<>());

        assertFalse(result.isSuccess());
        assertEquals(4803, result.getCode());
        verify(whSeatService, never()).systemState(anyLong(), anyString(), any(), any(), anyString());
    }

    private WhCallRecord record(long id, String status, int durationSec) {
        WhCallRecord record = new WhCallRecord();
        record.setId(id);
        record.setCallerUserId(7L);
        record.setTenantId(88L);
        record.setCallNo("WH-1");
        record.setStatus(status);
        record.setDurationSec(durationSec);
        record.setCallTime(new Date(System.currentTimeMillis() - 90_000));
        record.setPlatformType("MOCK");
        record.setFee(BigDecimal.ZERO);
        return record;
    }

    @Test
    @DisplayName("客户端上报 9999 秒被忽略，按服务端时间从接通时刻计算")
    void ignoresClientDuration() {
        WhCallRecord record = record(1L, "DIALING", 0);
        when(whCallRecordMapper.selectById(1L)).thenReturn(record);

        Map<String, Object> body = new HashMap<>(4);
        body.put("durationSec", 9999);
        body.put("duration", 9999);
        body.put("status", "connected");
        // 坐席端上报接通时刻：发起后 60 秒接通，挂断距接通约 30 秒
        body.put("answerTime", System.currentTimeMillis() - 30_000L);

        BaseResult<WhCallRecord> result = whCallController.end(1L, body);

        assertEquals(200, result.getCode());
        assertEquals("CONNECTED", result.getData().getStatus());
        int serverDuration = result.getData().getDurationSec();
        assertTrue(serverDuration >= 28 && serverDuration <= 32, "从接通起算约 30 秒，实际 " + serverDuration);
        assertNotNull(result.getData().getAnswerTime());
        verify(whBillingService).settle(any(), eq("CONNECTED"), eq(serverDuration), eq(88L), any());
        verify(whCallRecordMapper).updateById(any(WhCallRecord.class));
    }

    @Test
    @DisplayName("无接通信号时 answer_time 取服务端接通时刻，绝不写成 call_time，振铃不计费")
    void answerTimeIsConnectMomentNotCallTime() {
        WhCallRecord record = record(5L, "DIALING", 0);
        when(whCallRecordMapper.selectById(5L)).thenReturn(record);

        Map<String, Object> body = new HashMap<>(2);
        body.put("status", "CONNECTED");

        long before = System.currentTimeMillis();
        BaseResult<WhCallRecord> result = whCallController.end(5L, body);
        long after = System.currentTimeMillis();

        assertEquals(200, result.getCode());
        Date answerTime = result.getData().getAnswerTime();
        assertNotNull(answerTime);
        assertTrue(answerTime.getTime() >= before && answerTime.getTime() <= after,
                "answer_time 应为首个接通信号到达时刻");
        assertTrue(answerTime.after(result.getData().getCallTime()), "answer_time 不能等于发起时间");
        assertEquals(0, result.getData().getDurationSec(), "没有接通时长可计，振铃不计费");
        verify(whBillingService).settle(any(), eq("CONNECTED"), eq(0), eq(88L), any());
    }

    @Test
    @DisplayName("客户端上报的接通时间早于发起时间时夹到发起时间，时长不被放大")
    void answerTimeBeforeCallIsClamped() {
        WhCallRecord record = record(6L, "DIALING", 0);
        when(whCallRecordMapper.selectById(6L)).thenReturn(record);

        Map<String, Object> body = new HashMap<>(2);
        body.put("status", "CONNECTED");
        body.put("answer_time", record.getCallTime().getTime() - 60_000L);

        BaseResult<WhCallRecord> result = whCallController.end(6L, body);

        assertEquals(200, result.getCode());
        assertEquals(record.getCallTime(), result.getData().getAnswerTime());
        int serverDuration = result.getData().getDurationSec();
        assertTrue(serverDuration >= 85 && serverDuration <= 95, "按发起时间起算约 90 秒，实际 " + serverDuration);
    }

    @Test
    @DisplayName("非法状态直接拒绝，不更新记录、不计费")
    void rejectsIllegalStatus() {
        when(whCallRecordMapper.selectById(2L)).thenReturn(record(2L, "DIALING", 0));

        Map<String, Object> body = new HashMap<>(2);
        body.put("status", "TAMPERED");

        BaseResult<WhCallRecord> result = whCallController.end(2L, body);

        assertEquals(4600, result.getCode());
        verify(whCallRecordMapper, never()).updateById(any(WhCallRecord.class));
        verify(whBillingService, never()).settle(any(), anyString(), anyInt(), any(), any());
    }

    @Test
    @DisplayName("已结束通话重复挂断幂等：原样返回，不重算费用")
    void repeatedEndIsIdempotent() {
        WhCallRecord record = record(3L, "CONNECTED", 60);
        record.setCallEndTime(new Date());
        when(whCallRecordMapper.selectById(3L)).thenReturn(record);

        Map<String, Object> body = new HashMap<>(2);
        body.put("durationSec", 9999);
        body.put("status", "CONNECTED");

        BaseResult<WhCallRecord> result = whCallController.end(3L, body);

        assertEquals(200, result.getCode());
        assertEquals(60, result.getData().getDurationSec());
        verify(whCallRecordMapper, never()).updateById(any(WhCallRecord.class));
        verify(whBillingService, never()).settle(any(), anyString(), anyInt(), any(), any());
    }

    @Test
    @DisplayName("非本人发起的通话不允许挂断")
    void rejectsOtherAgentsCall() {
        WhCallRecord record = record(4L, "DIALING", 0);
        record.setCallerUserId(9L);
        when(whCallRecordMapper.selectById(4L)).thenReturn(record);

        Map<String, Object> body = new HashMap<>(2);
        body.put("status", "CONNECTED");

        BaseResult<WhCallRecord> result = whCallController.end(4L, body);

        assertEquals(4600, result.getCode());
        verify(whCallRecordMapper, never()).updateById(any(WhCallRecord.class));
    }
}
