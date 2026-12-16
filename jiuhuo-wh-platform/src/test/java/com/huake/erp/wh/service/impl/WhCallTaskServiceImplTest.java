package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhTaskDispatchLogMapper;
import com.huake.erp.wh.dao.mapper.WhTaskProgressSnapshotMapper;
import com.huake.erp.wh.entity.WhCallTask;
import com.huake.erp.wh.entity.WhTaskProgressSnapshot;
import com.huake.erp.wh.service.support.WhDataScopeService;
import com.huake.erp.wh.service.support.WhTaskProgressSupport;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 任务暂停/继续与进度回归
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhCallTaskServiceImplTest {

    @Mock
    private WhCallTaskMapper whCallTaskMapper;
    @Mock
    private WhCallTaskCustomerMapper whCallTaskCustomerMapper;
    @Mock
    private WhPhoneAuthMapper whPhoneAuthMapper;
    @Mock
    private WhTaskDispatchLogMapper whTaskDispatchLogMapper;
    @Mock
    private WhTaskProgressSnapshotMapper whTaskProgressSnapshotMapper;
    @Mock
    private WhTaskProgressSupport whTaskProgressSupport;
    @Mock
    private WhDataScopeService whDataScopeService;

    @InjectMocks
    private WhCallTaskServiceImpl service;

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, WhCallTask.class);
        TableInfoHelper.initTableInfo(assistant, WhTaskProgressSnapshot.class);
    }

    @AfterEach
    void clearUser() {
        SecurityUtil.clear();
    }

    @Test
    @DisplayName("暂停：PENDING -> PAUSED，记录原因并写审计")
    void pauseMovesPendingToPaused() {
        WhCallTask task = task("PENDING");
        when(whCallTaskMapper.selectById(1L)).thenReturn(task);
        when(whCallTaskMapper.update(any(), any())).thenReturn(1);
        when(whTaskProgressSupport.progress(any())).thenReturn(progress("PAUSED"));
        when(whTaskDispatchLogMapper.insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class))).thenReturn(1);

        BaseResult<Map<String, Object>> result = service.pause(1L, "线路维护");

        assertTrue(result.isSuccess());
        assertEquals("PAUSED", task.getStatus());
        assertEquals("线路维护", task.getPauseReason());
        assertEquals("PAUSED", result.getData().get("status"));
        verify(whTaskDispatchLogMapper).insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class));
    }

    @Test
    @DisplayName("暂停幂等：已暂停任务重复暂停直接返回当前进度")
    void pauseIsIdempotent() {
        WhCallTask task = task("PAUSED");
        when(whCallTaskMapper.selectById(1L)).thenReturn(task);
        when(whTaskProgressSupport.progress(any())).thenReturn(progress("PAUSED"));

        BaseResult<Map<String, Object>> result = service.pause(1L, null);

        assertTrue(result.isSuccess());
        verify(whCallTaskMapper, never()).update(any(), any());
        verify(whTaskDispatchLogMapper, never()).insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class));
    }

    @Test
    @DisplayName("暂停：已关闭任务拒绝操作")
    void pauseRejectsClosedTask() {
        when(whCallTaskMapper.selectById(1L)).thenReturn(task("CLOSED"));

        BaseResult<Map<String, Object>> result = service.pause(1L, null);

        assertFalse(result.isSuccess());
        assertEquals(4702, result.getCode());
    }

    @Test
    @DisplayName("继续：PAUSED -> PENDING 并立即允许派单")
    void resumeMovesPausedToPending() {
        WhCallTask task = task("PAUSED");
        when(whCallTaskMapper.selectById(1L)).thenReturn(task);
        when(whCallTaskMapper.update(any(), any())).thenReturn(1);
        when(whTaskProgressSupport.progress(any())).thenReturn(progress("PENDING"));
        when(whTaskDispatchLogMapper.insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class))).thenReturn(1);

        BaseResult<Map<String, Object>> result = service.resume(1L);

        assertTrue(result.isSuccess());
        assertEquals("PENDING", task.getStatus());
        assertEquals("PENDING", result.getData().get("status"));
        verify(whTaskDispatchLogMapper).insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class));
    }

    @Test
    @DisplayName("继续：非暂停任务拒绝")
    void resumeRejectsNonPausedTask() {
        when(whCallTaskMapper.selectById(1L)).thenReturn(task("PENDING"));

        BaseResult<Map<String, Object>> result = service.resume(1L);

        assertFalse(result.isSuccess());
        assertEquals(4702, result.getCode());
    }

    @Test
    @DisplayName("任务不存在：统一 404")
    void progressRejectsMissingTask() {
        when(whCallTaskMapper.selectById(anyLong())).thenReturn(null);

        BaseResult<Map<String, Object>> result = service.progress(1L);

        assertFalse(result.isSuccess());
        assertEquals(404, result.getCode());
    }

    @Test
    @DisplayName("进度趋势：按快照时间倒序取最近 N 条")
    void progressTrendReadsSnapshots() {
        WhTaskProgressSnapshot snapshot = new WhTaskProgressSnapshot();
        snapshot.setTaskId(1L);
        when(whCallTaskMapper.selectById(1L)).thenReturn(task("PENDING"));
        when(whDataScopeService.canViewTask(any())).thenReturn(true);
        when(whTaskProgressSnapshotMapper.selectList(any())).thenReturn(Collections.singletonList(snapshot));

        BaseResult<List<WhTaskProgressSnapshot>> result = service.progressTrend(1L, 24);

        assertTrue(result.isSuccess());
        assertEquals(1, result.getData().size());
    }

    @Test
    @DisplayName("进度批量：key 统一为字符串任务 id")
    void progressBatchUsesStringKeys() {
        Map<Long, Map<String, Object>> data = new HashMap<>();
        data.put(1L, progress("DIALING"));
        when(whTaskProgressSupport.batchProgress(any())).thenReturn(data);

        BaseResult<Map<String, Object>> result = service.progressBatch(Collections.singletonList(1L));

        assertTrue(result.isSuccess());
        assertTrue(result.getData().containsKey("1"));
    }

    @Test
    @DisplayName("暂停：普通坐席不能暂停他人任务，返回 403")
    void pauseRejectsOtherSeat() {
        loginAs(99L);
        when(whCallTaskMapper.selectById(1L)).thenReturn(task("PENDING"));

        BaseResult<Map<String, Object>> result = service.pause(1L, "越权暂停");

        assertFalse(result.isSuccess());
        assertEquals(403, result.getCode());
        verify(whCallTaskMapper, never()).update(any(), any());
        verify(whTaskDispatchLogMapper, never()).insert(any(com.huake.erp.wh.entity.WhTaskDispatchLog.class));
    }

    @Test
    @DisplayName("继续：普通坐席不能继续他人任务，返回 403")
    void resumeRejectsOtherSeat() {
        loginAs(99L);
        when(whCallTaskMapper.selectById(1L)).thenReturn(task("PAUSED"));

        BaseResult<Map<String, Object>> result = service.resume(1L);

        assertFalse(result.isSuccess());
        assertEquals(403, result.getCode());
        verify(whCallTaskMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("暂停：任务归属坐席可正常暂停")
    void ownerCanPauseTask() {
        loginAs(11L);
        WhCallTask task = task("PENDING");
        when(whCallTaskMapper.selectById(1L)).thenReturn(task);
        when(whDataScopeService.canViewTask(any())).thenReturn(true);
        when(whCallTaskMapper.update(any(), any())).thenReturn(1);
        when(whTaskProgressSupport.progress(any())).thenReturn(progress("PAUSED"));

        BaseResult<Map<String, Object>> result = service.pause(1L, "线路维护");

        assertTrue(result.isSuccess());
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
        task.setDeleteFlag(0);
        task.setOwnerUserId(11L);
        return task;
    }

    private Map<String, Object> progress(String status) {
        Map<String, Object> map = new HashMap<>();
        map.put("taskId", 1L);
        map.put("status", status);
        map.put("total", 10L);
        return map;
    }
}
