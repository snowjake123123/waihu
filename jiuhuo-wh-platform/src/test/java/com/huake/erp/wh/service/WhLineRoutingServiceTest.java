package com.huake.erp.wh.service;

import com.huake.erp.wh.dao.mapper.WhLineBindMapper;
import com.huake.erp.wh.dao.mapper.WhLineGroupMapper;
import com.huake.erp.wh.dao.mapper.WhLineHealthMapper;
import com.huake.erp.wh.dao.mapper.WhLineMapper;
import com.huake.erp.wh.dao.mapper.WhLineNumberMapper;
import com.huake.erp.wh.entity.WhLine;
import com.huake.erp.wh.entity.WhLineBind;
import com.huake.erp.wh.entity.WhLineNumber;
import com.huake.erp.wh.support.WhBizException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 线路选路解析单元测试。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WhLineRoutingServiceTest {

    @Mock
    private WhLineMapper whLineMapper;

    @Mock
    private WhLineBindMapper whLineBindMapper;

    @Mock
    private WhLineGroupMapper whLineGroupMapper;

    @Mock
    private WhLineNumberMapper whLineNumberMapper;

    @Mock
    private WhLineHealthMapper whLineHealthMapper;

    @Mock
    private WhLineSettings whLineSettings;

    @Mock
    private WhLineSwitchService whLineSwitchService;

    @InjectMocks
    private WhLineRoutingService whLineRoutingService;

    @Test
    @DisplayName("显式选择线路：返回 EXPLICIT 与默认号码")
    void explicitLineResolves() {
        WhLine line = line(100L, 88L, 1);
        when(whLineMapper.selectById(100L)).thenReturn(line);
        when(whLineSwitchService.stateOf(100L)).thenReturn(WhLineHealthService.STATE_HEALTHY);
        when(whLineNumberMapper.selectOne(any())).thenReturn(number(100L, "13800000000"));

        WhLineRoutingService.RouteResult result = whLineRoutingService.resolve(88L, 1L, 5L, null, 100L);

        assertTrue(result.isAvailable());
        assertEquals("EXPLICIT", result.getRouteMode());
        assertEquals("13800000000", result.getDefaultNumber());
        assertEquals(WhLineHealthService.STATE_HEALTHY, result.getState());
    }

    @Test
    @DisplayName("坐席绑定线路：无显式选择时按绑定返回 BOUND")
    void boundLineResolves() {
        WhLineBind bind = new WhLineBind();
        bind.setId(10L);
        bind.setBindType("SEAT");
        bind.setBindId(5L);
        bind.setLineId(200L);
        bind.setTenantId(88L);
        bind.setIsDefault(1);
        bind.setDeleteFlag(0);
        when(whLineBindMapper.selectList(any())).thenReturn(Collections.singletonList(bind));
        when(whLineMapper.selectById(200L)).thenReturn(line(200L, 88L, 1));
        when(whLineSwitchService.stateOf(200L)).thenReturn(WhLineHealthService.STATE_HEALTHY);
        when(whLineNumberMapper.selectOne(any())).thenReturn(number(200L, "13900000000"));

        WhLineRoutingService.RouteResult result = whLineRoutingService.resolve(88L, 1L, 5L, null, null);

        assertTrue(result.isAvailable());
        assertEquals("BOUND", result.getRouteMode());
        assertEquals(200L, result.getLine().getId());
    }

    @Test
    @DisplayName("无绑定关系：返回不可用，不抛异常")
    void noBindReturnsUnavailable() {
        when(whLineBindMapper.selectList(any())).thenReturn(Collections.emptyList());

        WhLineRoutingService.RouteResult result = whLineRoutingService.resolve(88L, 1L, 5L, null, null);

        assertFalse(result.isAvailable());
        assertEquals("未绑定线路", result.getMessage());
    }

    @Test
    @DisplayName("离线线路：即使显式选择也不可用")
    void offlineLineIsNotAvailable() {
        when(whLineMapper.selectById(300L)).thenReturn(line(300L, 88L, 1));
        when(whLineSwitchService.stateOf(300L)).thenReturn(WhLineHealthService.STATE_OFFLINE);
        when(whLineNumberMapper.selectOne(any())).thenReturn(number(300L, "13700000000"));

        WhLineRoutingService.RouteResult result = whLineRoutingService.resolve(88L, 1L, 5L, null, 300L);

        assertFalse(result.isAvailable());
        assertEquals("线路当前离线，已停止使用", result.getMessage());
    }

    @Test
    @DisplayName("跨租户显式选择：拒绝并提示")
    void otherTenantLineIsRejected() {
        when(whLineMapper.selectById(400L)).thenReturn(line(400L, 99L, 1));

        assertThrows(IllegalStateException.class,
                () -> whLineRoutingService.resolve(88L, 1L, 5L, null, 400L));
    }

    @Test
    @DisplayName("Q3：选择不存在的线路返回 404 业务码，而不是 500")
    void missingLineReturns404() {
        when(whLineMapper.selectById(999L)).thenReturn(null);

        WhBizException ex = assertThrows(WhBizException.class,
                () -> whLineRoutingService.selectLine(88L, 1L, 5L, 999L, "坐席"));

        assertEquals(404, ex.getCode());
    }

    private WhLine line(Long id, Long tenantId, int status) {
        WhLine line = new WhLine();
        line.setId(id);
        line.setTenantId(tenantId);
        line.setLineCode("LINE-" + id);
        line.setStatus(status);
        return line;
    }

    private WhLineNumber number(Long lineId, String phoneNo) {
        WhLineNumber number = new WhLineNumber();
        number.setId(1L);
        number.setLineId(lineId);
        number.setPhoneNo(phoneNo);
        number.setStatus(1);
        number.setDeleteFlag(0);
        return number;
    }
}
