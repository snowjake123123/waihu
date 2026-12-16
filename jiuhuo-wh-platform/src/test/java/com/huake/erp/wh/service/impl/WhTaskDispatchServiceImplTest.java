package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhSeatMapper;
import com.huake.erp.wh.dao.mapper.WhSeatSkillRelMapper;
import com.huake.erp.wh.dao.mapper.WhSeatStateMapper;
import com.huake.erp.wh.dao.mapper.WhTaskDispatchLogMapper;
import com.huake.erp.wh.dao.mapper.WhTaskProgressSnapshotMapper;
import com.huake.erp.wh.entity.WhCallTask;
import com.huake.erp.wh.entity.WhCallTaskCustomer;
import com.huake.erp.wh.entity.WhSeat;
import com.huake.erp.wh.entity.WhSeatSkillRel;
import com.huake.erp.wh.entity.WhSeatState;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.support.WhTaskProgressSupport;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 任务执行闭环：分配、预览、原子领取、并发校验、手动重试
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhTaskDispatchServiceImplTest {

    @Mock
    private WhCallTaskMapper whCallTaskMapper;
    @Mock
    private WhCallTaskCustomerMapper whCallTaskCustomerMapper;
    @Mock
    private WhTaskDispatchLogMapper whTaskDispatchLogMapper;
    @Mock
    private WhTaskProgressSnapshotMapper whTaskProgressSnapshotMapper;
    @Mock
    private WhSeatMapper whSeatMapper;
    @Mock
    private WhSeatStateMapper whSeatStateMapper;
    @Mock
    private WhSeatSkillRelMapper whSeatSkillRelMapper;
    @Mock
    private WhPhoneAuthMapper whPhoneAuthMapper;
    @Mock
    private WhTaskProgressSupport whTaskProgressSupport;
    @Mock
    private WhPlatformResolver whPlatformResolver;

    @InjectMocks
    private WhTaskDispatchServiceImpl service;

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, WhCallTask.class);
        TableInfoHelper.initTableInfo(assistant, WhCallTaskCustomer.class);
        TableInfoHelper.initTableInfo(assistant, WhSeat.class);
        TableInfoHelper.initTableInfo(assistant, WhSeatState.class);
        TableInfoHelper.initTableInfo(assistant, WhSeatSkillRel.class);
    }

    @AfterEach
    void clearUser() {
        SecurityUtil.clear();
    }

    @Test
    @DisplayName("负载均衡：200 条名单按当前未完成量均分到 3 个坐席")
    void assignBalancesByLoad() {
        mockLoopEnabled();
        when(whCallTaskMapper.selectById(1L)).thenReturn(task("PENDING"));
        when(whSeatMapper.selectList(any())).thenReturn(seats());
        when(whCallTaskCustomerMapper.selectList(any())).thenReturn(customers(200));
        when(whCallTaskCustomerMapper.countByUser(1L)).thenReturn(new ArrayList<>());
        when(whCallTaskCustomerMapper.selectCount(any())).thenReturn(0L);
        when(whCallTaskCustomerMapper.update(any(), any())).thenAnswer(inv -> sizeOfIds(inv.getArgument(1)));
        when(whCallTaskMapper.update(any(), any())).thenReturn(1);
        when(whTaskDispatchLogMapper.insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class))).thenReturn(1);

        Map<String, Object> body = new HashMap<>();
        body.put("taskId", 1L);
        body.put("mode", "AUTO");
        body.put("strategy", "LOAD_BALANCE");
        BaseResult<Map<String, Object>> result = service.assign(body);

        assertTrue(result.isSuccess());
        assertEquals(200, result.getData().get("assigned"), String.valueOf(result.getData()));
        List<Map<String, Object>> detail = (List<Map<String, Object>>) result.getData().get("detail");
        assertEquals(3, detail.size());
        assertEquals(67, detail.get(0).get("count"));
        assertEquals(67, detail.get(1).get("count"));
        assertEquals(66, detail.get(2).get("count"));
        verify(whTaskProgressSupport).refreshCounters(1L);
        verify(whTaskDispatchLogMapper, times(3)).insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class));
    }

    @Test
    @DisplayName("负载均衡：已有在途名单的坐席少分，避免旱涝不均")
    void assignRespectsExistingLoad() {
        mockLoopEnabled();
        when(whCallTaskMapper.selectById(1L)).thenReturn(task("PENDING"));
        when(whSeatMapper.selectList(any())).thenReturn(seats());
        when(whCallTaskCustomerMapper.selectList(any())).thenReturn(customers(4));
        List<Map<String, Object>> loads = new ArrayList<>();
        loads.add(loadRow(11L, 10));
        when(whCallTaskCustomerMapper.countByUser(1L)).thenReturn(loads);
        when(whCallTaskCustomerMapper.selectCount(any())).thenReturn(0L);
        List<UpdateWrapper<WhCallTaskCustomer>> wrappers = new ArrayList<>();
        when(whCallTaskCustomerMapper.update(any(), any())).thenAnswer(inv -> {
            wrappers.add(inv.getArgument(1));
            return sizeOfIds(inv.getArgument(1));
        });
        when(whCallTaskMapper.update(any(), any())).thenReturn(1);

        Map<String, Object> body = new HashMap<>();
        body.put("taskId", 1L);
        body.put("strategy", "LOAD_BALANCE");
        BaseResult<Map<String, Object>> result = service.assign(body);

        assertTrue(result.isSuccess());
        assertEquals(4, result.getData().get("assigned"), String.valueOf(result.getData()));
        assertEquals(2, wrappers.size());
        assertEquals(2, sizeOfIds(wrappers.get(0)));
        assertEquals(2, sizeOfIds(wrappers.get(1)));
        assertTrue(hasValue(wrappers.get(0), "12"));
        assertTrue(hasValue(wrappers.get(1), "13"));
    }

    @Test
    @DisplayName("分配预览只读，不落库")
    void previewDoesNotWrite() {
        mockLoopEnabled();
        when(whCallTaskMapper.selectById(1L)).thenReturn(task("PENDING"));
        when(whSeatMapper.selectList(any())).thenReturn(seats());
        when(whCallTaskCustomerMapper.selectList(any())).thenReturn(customers(6));
        when(whCallTaskCustomerMapper.countByUser(1L)).thenReturn(new ArrayList<>());
        when(whCallTaskCustomerMapper.selectCount(any())).thenReturn(6L);

        Map<String, Object> body = new HashMap<>();
        body.put("taskId", 1L);
        body.put("strategy", "ROUND_ROBIN");
        BaseResult<Map<String, Object>> result = service.preview(body);

        assertTrue(result.isSuccess());
        assertEquals(6, result.getData().get("assigned"));
        verify(whCallTaskCustomerMapper, never()).update(any(), any());
        verify(whTaskDispatchLogMapper, never()).insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class));
    }

    @Test
    @DisplayName("原子领取：条件更新失败即视为被抢走，不再派给第二个坐席")
    void pickReturnsConflictWhenClaimLost() {
        mockLoopEnabled();
        loginAs(11L);
        when(whSeatMapper.selectOne(any())).thenReturn(null);
        when(whCallTaskCustomerMapper.listPickTaskIds(11L)).thenReturn(Collections.singletonList(1L));
        when(whCallTaskMapper.selectById(1L)).thenReturn(task("PENDING"));
        when(whCallTaskCustomerMapper.selectPickCandidate(1L, 11L, 120)).thenReturn(99L);
        when(whCallTaskCustomerMapper.claim(99L, 11L, "坐席11", 120)).thenReturn(0);

        BaseResult<Map<String, Object>> result = service.pick(new HashMap<>());

        assertFalse(result.isSuccess());
        assertEquals(4705, result.getCode());
        verify(whCallTaskCustomerMapper, never()).selectById(anyLong());
        verify(whTaskDispatchLogMapper, never()).insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class));
    }

    @Test
    @DisplayName("原子领取成功：回写 DIALING 并记录领取日志")
    void pickClaimsSingleCustomer() {
        mockLoopEnabled();
        loginAs(11L);
        when(whSeatMapper.selectOne(any())).thenReturn(null);
        when(whCallTaskCustomerMapper.listPickTaskIds(11L)).thenReturn(Collections.singletonList(1L));
        when(whCallTaskMapper.selectById(1L)).thenReturn(task("PENDING"));
        when(whCallTaskCustomerMapper.selectPickCandidate(1L, 11L, 120)).thenReturn(99L);
        when(whCallTaskCustomerMapper.claim(99L, 11L, "坐席11", 120)).thenReturn(1);
        WhCallTaskCustomer customer = new WhCallTaskCustomer();
        customer.setId(99L);
        customer.setTaskId(1L);
        customer.setPhone("13800000000");
        customer.setCustomerName("测试客户");
        customer.setAttemptCount(1);
        when(whCallTaskCustomerMapper.selectById(99L)).thenReturn(customer);
        when(whCallTaskMapper.update(any(), any())).thenReturn(1);
        when(whTaskDispatchLogMapper.insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class))).thenReturn(1);

        BaseResult<Map<String, Object>> result = service.pick(new HashMap<>());

        assertTrue(result.isSuccess());
        assertEquals(99L, result.getData().get("customerId"));
        assertEquals("测试客户", result.getData().get("customerName"));
        verify(whTaskProgressSupport).refreshCounters(1L);
        verify(whTaskDispatchLogMapper).insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class));
    }

    @Test
    @DisplayName("并发上限：已有一条在途名单时，max_concurrent=1 的坐席不能再领")
    void pickRejectsWhenConcurrencyFull() {
        mockLoopEnabled();
        loginAs(11L);
        WhSeat seat = seat(11L, "A001");
        seat.setMaxConcurrent(1);
        when(whSeatMapper.selectOne(any())).thenReturn(seat);
        WhSeatState state = new WhSeatState();
        state.setSeatId(seat.getId());
        state.setState("IDLE");
        state.setConcurrencyUsed(0);
        when(whSeatStateMapper.selectOne(any())).thenReturn(state);
        when(whCallTaskCustomerMapper.countDialingByUser(11L)).thenReturn(1);

        BaseResult<Map<String, Object>> result = service.pick(new HashMap<>());

        assertFalse(result.isSuccess());
        assertEquals(4705, result.getCode());
        assertTrue(result.getMsg().contains("并发上限"));
        verify(whCallTaskCustomerMapper, never()).claim(anyLong(), anyLong(), anyString(), anyInt());
    }

    @Test
    @DisplayName("手动重试：未接通名单按失败码重新入队并刷新进度")
    void manualRetryRequeuesUnreached() {
        mockLoopEnabled();
        WhCallTask task = task("PENDING");
        task.setRetryMax(2);
        when(whCallTaskMapper.selectById(1L)).thenReturn(task);
        when(whCallTaskCustomerMapper.selectCount(any())).thenReturn(1L);
        WhCallTaskCustomer customer = new WhCallTaskCustomer();
        customer.setId(5L);
        customer.setTaskId(1L);
        customer.setDialStatus("UNREACHED");
        customer.setAttemptCount(1);
        customer.setFailCode("NO_ANSWER");
        when(whCallTaskCustomerMapper.selectList(any())).thenReturn(Collections.singletonList(customer));
        when(whCallTaskCustomerMapper.update(any(), any())).thenReturn(1);
        when(whTaskDispatchLogMapper.insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class))).thenReturn(1);

        Map<String, Object> body = new HashMap<>();
        body.put("scope", "FILTER");
        body.put("failCodes", Collections.singletonList("NO_ANSWER"));
        BaseResult<Map<String, Object>> result = service.retry(1L, body);

        assertTrue(result.isSuccess());
        assertEquals(1, result.getData().get("requeued"));
        assertEquals(0L, result.getData().get("skipped"));
        verify(whTaskProgressSupport).refreshCounters(1L);
    }

    @Test
    @DisplayName("扫描重试：DIALING 超时与到点重试都计入处理量")
    void scanRetryHandlesTimeoutAndDueRetries() {
        WhCallTask task = task("DIALING");
        task.setRetryMax(2);
        task.setRetryIntervalSec(60);
        when(whCallTaskMapper.selectList(any())).thenReturn(Collections.singletonList(task));
        when(whPlatformResolver.config(eq("task.dialing.timeout.sec"), anyString())).thenReturn("600");
        when(whCallTaskCustomerMapper.markDialingTimeout(eq(1L), eq(600), any())).thenReturn(2);
        when(whCallTaskCustomerMapper.update(any(), any())).thenReturn(1);

        int handled = service.scanRetry();

        assertEquals(3, handled);
        verify(whTaskProgressSupport).refreshCounters(1L);
        verify(whTaskDispatchLogMapper).insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class));
    }

    private void mockLoopEnabled() {
        lenient().when(whPlatformResolver.config(eq("task.loop.enabled"), anyString())).thenReturn("true");
        lenient().when(whPlatformResolver.config(eq("task.pick.lock.sec"), anyString())).thenReturn("120");
        lenient().when(whPlatformResolver.config(eq("seat.enforce.online"), anyString())).thenReturn("false");
    }

    private void loginAs(Long userId) {
        SecurityUserInfo user = new SecurityUserInfo();
        user.setUserId(userId);
        user.setRealName("坐席" + userId);
        user.setTenantId(1L);
        SecurityUtil.setUser(user);
    }

    private WhCallTask task(String status) {
        WhCallTask task = new WhCallTask();
        task.setId(1L);
        task.setTaskName("测试任务");
        task.setStatus(status);
        task.setOwnerUserId(11L);
        task.setOwnerUserName("坐席11");
        task.setDeleteFlag(0);
        task.setRetryMax(0);
        task.setRetryIntervalSec(1800);
        task.setAssignMode("MANUAL");
        return task;
    }

    private List<WhSeat> seats() {
        List<WhSeat> seats = new ArrayList<>();
        seats.add(seat(11L, "A001"));
        seats.add(seat(12L, "A002"));
        seats.add(seat(13L, "A003"));
        return seats;
    }

    private WhSeat seat(Long userId, String seatNo) {
        WhSeat seat = new WhSeat();
        seat.setId(userId + 1000);
        seat.setUserId(userId);
        seat.setSeatNo(seatNo);
        seat.setSeatName("坐席" + userId);
        seat.setStatus("ENABLED");
        seat.setWorkStatus("IDLE");
        seat.setMaxConcurrent(1);
        seat.setDeleteFlag(0);
        seat.setTenantId(1L);
        return seat;
    }

    private List<WhCallTaskCustomer> customers(int count) {
        List<WhCallTaskCustomer> list = new ArrayList<>();
        for (long i = 1; i <= count; i++) {
            WhCallTaskCustomer customer = new WhCallTaskCustomer();
            customer.setId(i);
            customer.setTaskId(1L);
            customer.setDialStatus("PENDING");
            customer.setDeleteFlag(0);
            list.add(customer);
        }
        return list;
    }

    private Map<String, Object> loadRow(Long userId, long pending) {
        Map<String, Object> row = new HashMap<>();
        row.put("userId", userId);
        row.put("userName", "坐席" + userId);
        row.put("pending", pending);
        row.put("dialing", 0L);
        return row;
    }

    private boolean hasValue(UpdateWrapper<WhCallTaskCustomer> wrapper, String expected) {
        for (Object value : wrapper.getParamNameValuePairs().values()) {
            if (value != null && expected.equals(String.valueOf(value))) {
                return true;
            }
        }
        return false;
    }

    private int sizeOfIds(UpdateWrapper<WhCallTaskCustomer> wrapper) {
        // IN 列表在渲染 where 片段后才生成占位参数，这里按占位符个数还原本批条数
        String segment = wrapper.getSqlSegment();
        int start = segment.indexOf("id IN");
        if (start < 0) {
            return 0;
        }
        int count = 0;
        int from = start;
        String token = "ew.paramNameValuePairs";
        while ((from = segment.indexOf(token, from)) >= 0) {
            count++;
            from += token.length();
        }
        return count;
    }
}
