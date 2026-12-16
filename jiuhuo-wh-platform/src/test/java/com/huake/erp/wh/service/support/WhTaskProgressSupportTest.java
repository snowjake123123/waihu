package com.huake.erp.wh.service.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskMapper;
import com.huake.erp.wh.entity.WhCallTask;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 任务进度统一口径：total = 可拨 + 待重试 + 拨打中 + 接通 + 未接
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhTaskProgressSupportTest {

    @Mock
    private WhCallTaskMapper whCallTaskMapper;

    @Mock
    private WhCallTaskCustomerMapper whCallTaskCustomerMapper;

    @Mock
    private WhCallRecordMapper whCallRecordMapper;

    @InjectMocks
    private WhTaskProgressSupport support;

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, WhCallTask.class);
    }

    @Test
    @DisplayName("进度口径：各状态相加等于总数，接通率按已拨完计算")
    void progressUsesUnifiedCaliber() {
        WhCallTask task = new WhCallTask();
        task.setId(1L);
        task.setStatus("DIALING");
        when(whCallTaskCustomerMapper.countByDialStatus(1L)).thenReturn(rows());
        when(whCallTaskCustomerMapper.countByUser(1L)).thenReturn(new ArrayList<>());
        Map<String, Object> today = new HashMap<>();
        today.put("todayCalled", 10L);
        today.put("todayConnected", 4L);
        today.put("avgDurationSec", 60);
        when(whCallRecordMapper.statTaskToday(anyLong(), any(Date.class))).thenReturn(today);
        when(whCallRecordMapper.countTaskCallsSince(anyLong(), any(Date.class))).thenReturn(30);

        Map<String, Object> result = support.progress(task);

        assertEquals(40L, result.get("total"));
        assertEquals(20L, result.get("pending"));
        assertEquals(10L, result.get("retryPending"));
        assertEquals(5L, result.get("connected"));
        assertEquals(5L, result.get("unreached"));
        assertEquals(0L, result.get("dialing"));
        long sum = num(result.get("pending")) + num(result.get("retryPending")) + num(result.get("dialing"))
                + num(result.get("connected")) + num(result.get("unreached"));
        assertEquals(40L, sum);
        assertEquals(new BigDecimal("50.00"), result.get("connectRate"));
        assertEquals(new BigDecimal("25.00"), result.get("callRate"));
        // 30 分钟内已拨 30 条 => 1 条/分钟，20 条待拨约需 20 分钟
        assertEquals(20L, result.get("estimateFinishMinutes"));
    }

    @Test
    @DisplayName("刷新冗余计数：待拨与待重试分开写，拨打数不重复计数")
    void refreshCountersWritesSeparatedCounts() {
        WhCallTask task = new WhCallTask();
        task.setId(1L);
        when(whCallTaskMapper.selectById(1L)).thenReturn(task);
        when(whCallTaskCustomerMapper.countByDialStatus(1L)).thenReturn(rows());
        when(whCallTaskCustomerMapper.countByUser(1L)).thenReturn(new ArrayList<>());
        when(whCallRecordMapper.statTaskToday(anyLong(), any(Date.class))).thenReturn(null);
        when(whCallRecordMapper.countTaskCallsSince(anyLong(), any(Date.class))).thenReturn(0);

        support.refreshCounters(1L);

        ArgumentCaptor<UpdateWrapper<WhCallTask>> captor = ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(whCallTaskMapper).update(any(), captor.capture());
        String sql = captor.getValue().getSqlSet();
        assertTrue(sql.contains("pending_count"), sql);
        assertTrue(sql.contains("retry_pending_count"), sql);
        assertTrue(sql.contains("connected_count"), sql);
        assertTrue(sql.contains("unreached_count"), sql);
        assertTrue(sql.contains("called_count"), sql);
        java.util.Collection<Object> values = captor.getValue().getParamNameValuePairs().values();
        assertTrue(values.contains(20L), values.toString());
        assertTrue(values.contains(10L), values.toString());
        assertTrue(values.contains(5L), values.toString());
        assertTrue(values.contains(40L), values.toString());
    }

    @Test
    @DisplayName("批量进度：按任务分组且保留没有名单的任务")
    void batchProgressGroupsByTask() {
        Map<String, Object> row = new HashMap<>();
        row.put("taskId", 1L);
        row.put("dialStatus", "PENDING");
        row.put("total", 10L);
        row.put("pendingCnt", 6L);
        row.put("retryCnt", 4L);
        row.put("dialingCnt", 0L);
        row.put("connectedCnt", 0L);
        row.put("unreachedCnt", 0L);
        when(whCallTaskCustomerMapper.countByTaskIds(Arrays.asList(1L, 2L))).thenReturn(Arrays.asList(row));

        Map<Long, Map<String, Object>> result = support.batchProgress(Arrays.asList(1L, 2L));

        assertEquals(2, result.size());
        assertEquals(10L, result.get(1L).get("total"));
        assertEquals(6L, result.get(1L).get("pending"));
        assertEquals(0L, result.get(2L).get("total"));
    }

    private List<Map<String, Object>> rows() {
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(row("PENDING", 30, 20, 10, 0, 0, 0));
        rows.add(row("CONNECTED", 5, 0, 0, 0, 5, 0));
        rows.add(row("UNREACHED", 5, 0, 0, 0, 0, 5));
        return rows;
    }

    private Map<String, Object> row(String status, long total, long pending, long retry,
                                    long dialing, long connected, long unreached) {
        Map<String, Object> row = new HashMap<>();
        row.put("dialStatus", status);
        row.put("total", total);
        row.put("pendingCnt", pending);
        row.put("retryCnt", retry);
        row.put("dialingCnt", dialing);
        row.put("connectedCnt", connected);
        row.put("unreachedCnt", unreached);
        row.put("assignedCnt", total);
        return row;
    }

    private static long num(Object value) {
        return WhTaskProgressSupport.num(value);
    }
}
