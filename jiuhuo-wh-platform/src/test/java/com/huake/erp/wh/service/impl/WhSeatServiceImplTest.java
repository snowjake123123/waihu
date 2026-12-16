package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAppMapper;
import com.huake.erp.wh.dao.mapper.WhSeatMapper;
import com.huake.erp.wh.dao.mapper.WhSeatSkillMapper;
import com.huake.erp.wh.dao.mapper.WhSeatSkillRelMapper;
import com.huake.erp.wh.dao.mapper.WhSeatStateLogMapper;
import com.huake.erp.wh.dao.mapper.WhSeatStateMapper;
import com.huake.erp.wh.entity.WhSeat;
import com.huake.erp.wh.entity.WhSeatSkill;
import com.huake.erp.wh.entity.WhSeatSkillRel;
import com.huake.erp.wh.entity.WhSeatState;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.support.WhBizException;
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
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 坐席状态机、心跳与超时下线
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhSeatServiceImplTest {

    @Mock
    private WhSeatMapper whSeatMapper;
    @Mock
    private WhSeatSkillMapper whSeatSkillMapper;
    @Mock
    private WhSeatSkillRelMapper whSeatSkillRelMapper;
    @Mock
    private WhSeatStateMapper whSeatStateMapper;
    @Mock
    private WhSeatStateLogMapper whSeatStateLogMapper;
    @Mock
    private WhPlatformAppMapper whPlatformAppMapper;
    @Mock
    private WhPhoneAuthMapper whPhoneAuthMapper;
    @Mock
    private WhCallRecordMapper whCallRecordMapper;
    @Mock
    private WhPlatformResolver whPlatformResolver;

    @InjectMocks
    private WhSeatServiceImpl service;

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, WhSeat.class);
        TableInfoHelper.initTableInfo(assistant, WhSeatSkill.class);
        TableInfoHelper.initTableInfo(assistant, WhSeatSkillRel.class);
        TableInfoHelper.initTableInfo(assistant, WhSeatState.class);
    }

    @AfterEach
    void clearUser() {
        SecurityUtil.clear();
    }

    @Test
    @DisplayName("状态机：离线 -> 空闲 允许，写状态流水")
    void offlineToIdleAllowed() {
        WhSeat seat = seat();
        when(whSeatMapper.selectById(1001L)).thenReturn(seat);
        when(whSeatStateMapper.selectOne(any())).thenReturn(state("OFFLINE"));
        when(whSeatStateMapper.update(any(), any())).thenReturn(1);
        when(whSeatMapper.update(any(), any())).thenReturn(1);
        when(whSeatStateLogMapper.insert(any(com.huake.erp.wh.entity.WhSeatStateLog.class))).thenReturn(1);

        BaseResult<Map<String, Object>> result = service.changeState("IDLE", null, 1001L, "SEAT", 11L);

        assertTrue(result.isSuccess());
        assertEquals("IDLE", result.getData().get("state"));
        verify(whSeatStateLogMapper).insert(any(com.huake.erp.wh.entity.WhSeatStateLog.class));
    }

    @Test
    @DisplayName("状态机：通话中坐席本人不能小休/下线")
    void talkingSeatCannotBreakOrOffline() {
        when(whSeatMapper.selectById(1001L)).thenReturn(seat());
        when(whSeatStateMapper.selectOne(any())).thenReturn(state("TALKING"));

        BaseResult<Map<String, Object>> breakResult = service.changeState("BREAK", "午休", 1001L, "SEAT", 11L);
        BaseResult<Map<String, Object>> offlineResult = service.changeState("OFFLINE", null, 1001L, "SEAT", 11L);

        assertFalse(breakResult.isSuccess());
        assertEquals(4803, breakResult.getCode());
        assertFalse(offlineResult.isSuccess());
        assertEquals(4803, offlineResult.getCode());
        verify(whSeatStateMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("状态机：离线不能直接进入通话")
    void offlineCannotJumpToTalking() {
        when(whSeatMapper.selectById(1001L)).thenReturn(seat());
        when(whSeatStateMapper.selectOne(any())).thenReturn(state("OFFLINE"));

        BaseResult<Map<String, Object>> result = service.changeState("TALKING", null, 1001L, "SYSTEM", null);

        assertFalse(result.isSuccess());
        assertEquals(4802, result.getCode());
    }

    @Test
    @DisplayName("状态机：班长可强制把通话中坐席下线，并清零并发")
    void supervisorCanForceOfflineTalkingSeat() {
        when(whSeatMapper.selectById(1001L)).thenReturn(seat());
        when(whSeatStateMapper.selectOne(any())).thenReturn(state("TALKING"));
        when(whSeatStateMapper.update(any(), any())).thenReturn(1);
        when(whSeatMapper.update(any(), any())).thenReturn(1);
        when(whSeatStateLogMapper.insert(any(com.huake.erp.wh.entity.WhSeatStateLog.class))).thenReturn(1);

        BaseResult<Map<String, Object>> result = service.changeState("OFFLINE", "班长强制下线", 1001L, "SUPERVISOR", 1L);

        assertTrue(result.isSuccess());
        assertEquals("OFFLINE", result.getData().get("state"));
    }

    @Test
    @DisplayName("心跳：在线坐席刷新心跳并返回并发占用与允许的下一状态")
    void heartbeatRefreshesState() {
        loginAs(11L);
        WhSeat seat = seat();
        when(whSeatMapper.selectOne(any())).thenReturn(seat);
        WhSeatState state = state("IDLE");
        when(whSeatStateMapper.selectOne(any())).thenReturn(state);
        when(whSeatStateMapper.update(any(), any())).thenReturn(1);

        BaseResult<Map<String, Object>> result = service.heartbeat(null);

        assertTrue(result.isSuccess());
        assertEquals("IDLE", result.getData().get("state"));
        assertEquals(1, result.getData().get("maxConcurrent"));
        verify(whSeatStateMapper).update(any(), any());
    }

    @Test
    @DisplayName("心跳超时：空闲坐席自动离线")
    void idleSeatGoesOfflineAfterHeartbeatTimeout() {
        when(whPlatformResolver.config(eq("seat.heartbeat.timeout.sec"), anyString())).thenReturn("90");
        when(whPlatformResolver.config(eq("seat.acw.timeout.sec"), anyString())).thenReturn("30");
        WhSeatState state = state("IDLE");
        state.setHeartbeatTime(new Date(System.currentTimeMillis() - 120000L));
        when(whSeatStateMapper.selectList(any())).thenReturn(Collections.singletonList(state));
        when(whSeatMapper.selectById(1001L)).thenReturn(seat());
        when(whSeatStateMapper.update(any(), any())).thenReturn(1);
        when(whSeatMapper.update(any(), any())).thenReturn(1);
        when(whSeatStateLogMapper.insert(any(com.huake.erp.wh.entity.WhSeatStateLog.class))).thenReturn(1);

        int handled = service.heartbeatTimeoutScan();

        assertEquals(1, handled);
        verify(whSeatStateLogMapper).insert(any(com.huake.erp.wh.entity.WhSeatStateLog.class));
    }

    @Test
    @DisplayName("心跳超时：通话中坐席不会被误下线")
    void talkingSeatIsNotForcedOfflineByHeartbeat() {
        when(whPlatformResolver.config(eq("seat.heartbeat.timeout.sec"), anyString())).thenReturn("90");
        when(whPlatformResolver.config(eq("seat.acw.timeout.sec"), anyString())).thenReturn("30");
        WhSeatState state = state("TALKING");
        state.setHeartbeatTime(new Date(System.currentTimeMillis() - 120000L));
        when(whSeatStateMapper.selectList(any())).thenReturn(Collections.singletonList(state));
        when(whSeatMapper.selectById(1001L)).thenReturn(seat());

        int handled = service.heartbeatTimeoutScan();

        assertEquals(0, handled);
        verify(whSeatStateMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("技能组：多个主技能组返回业务码 4801，不再抛 IllegalArgumentException")
    void bindSkillsRejectsMultiplePrimaryWithBizCode() {
        when(whSeatSkillMapper.selectById(anyLong())).thenReturn(new WhSeatSkill());
        List<Map<String, Object>> groups = new ArrayList<>();
        groups.add(skillGroup(1L, true));
        groups.add(skillGroup(2L, true));

        BaseResult<Integer> result = service.bindSkills(Collections.singletonList(1001L), groups);

        assertFalse(result.isSuccess());
        assertEquals(4801, result.getCode());
        verify(whSeatSkillRelMapper, never()).update(any(), any());
        verify(whSeatMapper, never()).selectById(anyLong());
    }

    @Test
    @DisplayName("状态机：小休中流转到振铃属于非法流转，必须抛 4803 不能静默")
    void breakToRingingThrowsBizCode() {
        when(whSeatMapper.selectById(1001L)).thenReturn(seat());
        when(whSeatStateMapper.selectOne(any())).thenReturn(state("BREAK"));

        WhBizException ex = assertThrows(WhBizException.class,
                () -> service.systemState(1001L, "RINGING", 9001L, null, "发起外呼"));

        assertEquals(4803, ex.getCode());
        verify(whSeatStateMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("状态机：振铃占并发、话后释放并发，concurrency_used 与状态同步")
    void systemStateTracksConcurrency() {
        when(whSeatMapper.selectById(1001L)).thenReturn(seat());
        when(whSeatStateMapper.selectOne(any())).thenReturn(state("IDLE"));
        when(whSeatStateMapper.update(any(), any())).thenReturn(1);
        when(whSeatMapper.update(any(), any())).thenReturn(1);
        when(whSeatStateLogMapper.insert(any(com.huake.erp.wh.entity.WhSeatStateLog.class))).thenReturn(1);

        service.systemState(1001L, "RINGING", 9001L, null, "发起外呼");

        ArgumentCaptor<UpdateWrapper> ringCaptor = ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(whSeatStateMapper, atLeastOnce()).update(any(), ringCaptor.capture());
        UpdateWrapper ringUpdate = ringCaptor.getAllValues().get(ringCaptor.getAllValues().size() - 1);
        assertTrue(ringUpdate.getSqlSet().contains("concurrency_used"),
                ringUpdate.getSqlSet());
        assertTrue(ringUpdate.getParamNameValuePairs().containsValue(1),
                String.valueOf(ringUpdate.getParamNameValuePairs()));

        WhSeatState talking = state("TALKING");
        talking.setConcurrencyUsed(1);
        when(whSeatStateMapper.selectOne(any())).thenReturn(talking);
        service.systemState(1001L, "ACW", 9001L, null, "通话结束");

        ArgumentCaptor<UpdateWrapper> acwCaptor = ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(whSeatStateMapper, atLeastOnce()).update(any(), acwCaptor.capture());
        UpdateWrapper acwUpdate = acwCaptor.getAllValues().get(acwCaptor.getAllValues().size() - 1);
        assertTrue(acwUpdate.getSqlSet().contains("concurrency_used"), acwUpdate.getSqlSet());
        assertTrue(acwUpdate.getParamNameValuePairs().containsValue(0),
                String.valueOf(acwUpdate.getParamNameValuePairs()));
    }

    private Map<String, Object> skillGroup(Long skillGroupId, boolean primary) {
        Map<String, Object> item = new HashMap<>();
        item.put("skillGroupId", skillGroupId);
        item.put("isPrimary", primary);
        item.put("level", 1);
        return item;
    }

    private void loginAs(Long userId) {
        SecurityUserInfo user = new SecurityUserInfo();
        user.setUserId(userId);
        user.setRealName("坐席" + userId);
        user.setTenantId(1L);
        SecurityUtil.setUser(user);
    }

    private WhSeat seat() {
        WhSeat seat = new WhSeat();
        seat.setId(1001L);
        seat.setUserId(11L);
        seat.setSeatNo("A001");
        seat.setSeatName("坐席11");
        seat.setStatus("ENABLED");
        seat.setWorkStatus("OFFLINE");
        seat.setMaxConcurrent(1);
        seat.setDeleteFlag(0);
        seat.setTenantId(1L);
        return seat;
    }

    private WhSeatState state(String state) {
        WhSeatState row = new WhSeatState();
        row.setId(100001L);
        row.setSeatId(1001L);
        row.setState(state);
        row.setStateTime(new Date(System.currentTimeMillis() - 10000L));
        row.setHeartbeatTime(new Date());
        row.setConcurrencyUsed(0);
        row.setDeleteFlag(0);
        row.setTenantId(1L);
        return row;
    }
}
