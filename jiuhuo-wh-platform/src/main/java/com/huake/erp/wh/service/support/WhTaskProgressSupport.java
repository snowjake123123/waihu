package com.huake.erp.wh.service.support;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskMapper;
import com.huake.erp.wh.entity.WhCallTask;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 任务进度统一口径。
 * <p>
 * 所有页面（任务列表、进度卡、看板、快照任务）都从这里取数，避免前后端各算一套：
 * pending（可拨）+ retryPending（未到重试时间）+ dialing + connected + unreached = total。
 *
 * @author mcf
 * @since 2026-12-16
 */
@Component
public class WhTaskProgressSupport {

    private static final long HALF_HOUR_MILLIS = 30 * 60 * 1000L;

    @Resource
    private WhCallTaskMapper whCallTaskMapper;

    @Resource
    private WhCallTaskCustomerMapper whCallTaskCustomerMapper;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    /**
     * 单任务进度
     *
     * @param task 任务
     * @return 进度指标
     */
    public Map<String, Object> progress(WhCallTask task) {
        Map<String, Object> result = new LinkedHashMap<>(24);
        long total = 0;
        long pending = 0;
        long retryPending = 0;
        long dialing = 0;
        long connected = 0;
        long unreached = 0;
        long assigned = 0;
        List<Map<String, Object>> rows = task == null || task.getId() == null
                ? new ArrayList<>() : whCallTaskCustomerMapper.countByDialStatus(task.getId());
        for (Map<String, Object> row : rows) {
            total += num(row.get("total"));
            pending += num(row.get("pendingCnt"));
            retryPending += num(row.get("retryCnt"));
            dialing += num(row.get("dialingCnt"));
            connected += num(row.get("connectedCnt"));
            unreached += num(row.get("unreachedCnt"));
            assigned += num(row.get("assignedCnt"));
        }
        long finished = connected + unreached;
        result.put("taskId", task == null ? null : task.getId());
        result.put("status", task == null ? null : task.getStatus());
        result.put("total", total);
        result.put("pending", pending);
        result.put("retryPending", retryPending);
        result.put("dialing", dialing);
        result.put("connected", connected);
        result.put("unreached", unreached);
        result.put("assigned", assigned);
        result.put("unassigned", Math.max(total - assigned, 0));
        result.put("connectRate", rate(connected, finished));
        result.put("callRate", rate(finished, total));
        result.put("pausedTime", task == null ? null : task.getPausedTime());
        result.put("pauseReason", task == null ? null : task.getPauseReason());

        if (task != null && task.getId() != null) {
            Date todayStart = Date.from(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant());
            Map<String, Object> today = whCallRecordMapper.statTaskToday(task.getId(), todayStart);
            long todayCalled = today == null ? 0 : num(today.get("todayCalled"));
            long todayConnected = today == null ? 0 : num(today.get("todayConnected"));
            long avgDuration = today == null ? 0 : Math.round(dbl(today.get("avgDurationSec")));
            int recentCalls = whCallRecordMapper.countTaskCallsSince(task.getId(),
                    new Date(System.currentTimeMillis() - HALF_HOUR_MILLIS));
            double perMinute = recentCalls / 30.0;
            long estimate = pending == 0 ? 0 : (long) Math.ceil(pending / Math.max(perMinute, 1.0));
            result.put("todayCalled", todayCalled);
            result.put("todayConnected", todayConnected);
            result.put("avgDurationSec", avgDuration);
            result.put("estimateFinishMinutes", estimate);
            result.put("byUser", byUser(task.getId()));
        }
        result.put("updatedAt", new Date());
        return result;
    }

    /**
     * 按坐席维度统计
     */
    public List<Map<String, Object>> byUser(Long taskId) {
        List<Map<String, Object>> rows = whCallTaskCustomerMapper.countByUser(taskId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            long called = num(row.get("called"));
            long connected = num(row.get("connected"));
            Map<String, Object> item = new LinkedHashMap<>(8);
            item.put("userId", row.get("userId") == null ? null : String.valueOf(row.get("userId")));
            item.put("userName", row.get("userName"));
            item.put("assigned", num(row.get("assigned")));
            item.put("called", called);
            item.put("connected", connected);
            item.put("pending", num(row.get("pending")));
            item.put("connectRate", rate(connected, called));
            result.add(item);
        }
        result.sort(Comparator.comparingLong(m -> -num(m.get("assigned"))));
        return result;
    }

    /**
     * 批量进度（列表页），key 为任务 id
     */
    public Map<Long, Map<String, Object>> batchProgress(List<Long> taskIds) {
        Map<Long, Map<String, Object>> result = new LinkedHashMap<>();
        if (taskIds == null || taskIds.isEmpty()) {
            return result;
        }
        List<Long> validIds = new ArrayList<>();
        for (Long id : taskIds) {
            if (id != null) {
                validIds.add(id);
            }
        }
        if (validIds.isEmpty()) {
            return result;
        }
        List<Map<String, Object>> rows = whCallTaskCustomerMapper.countByTaskIds(validIds);
        for (Long taskId : taskIds) {
            Map<String, Object> item = new LinkedHashMap<>(16);
            item.put("taskId", taskId);
            item.put("total", 0L);
            item.put("pending", 0L);
            item.put("retryPending", 0L);
            item.put("dialing", 0L);
            item.put("connected", 0L);
            item.put("unreached", 0L);
            result.put(taskId, item);
        }
        for (Map<String, Object> row : rows) {
            Long taskId = row.get("taskId") == null ? null : Long.parseLong(row.get("taskId").toString());
            Map<String, Object> item = taskId == null ? null : result.get(taskId);
            if (item == null) {
                continue;
            }
            item.put("total", num(item.get("total")) + num(row.get("total")));
            item.put("pending", num(item.get("pending")) + num(row.get("pendingCnt")));
            item.put("retryPending", num(item.get("retryPending")) + num(row.get("retryCnt")));
            item.put("dialing", num(item.get("dialing")) + num(row.get("dialingCnt")));
            item.put("connected", num(item.get("connected")) + num(row.get("connectedCnt")));
            item.put("unreached", num(item.get("unreached")) + num(row.get("unreachedCnt")));
        }
        for (Map<String, Object> item : result.values()) {
            long connected = num(item.get("connected"));
            long unreached = num(item.get("unreached"));
            item.put("connectRate", rate(connected, connected + unreached));
        }
        return result;
    }

    /**
     * 刷新任务冗余计数（分配/领取/重试后调用）
     */
    public void refreshCounters(Long taskId) {
        if (taskId == null) {
            return;
        }
        Map<String, Object> progress = progress(load(taskId));
        long total = num(progress.get("total"));
        long pending = num(progress.get("pending"));
        long retryPending = num(progress.get("retryPending"));
        long connected = num(progress.get("connected"));
        long unreached = num(progress.get("unreached"));
        UpdateWrapper<WhCallTask> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", taskId)
                .set("total_count", total)
                .set("pending_count", pending)
                .set("called_count", Math.max(total - pending - retryPending, 0))
                .set("connected_count", connected)
                .set("unreached_count", unreached)
                .set("retry_pending_count", retryPending);
        whCallTaskMapper.update(null, wrapper);
    }

    /**
     * 按 id 读取任务，供刷新计数使用
     */
    public WhCallTask load(Long taskId) {
        return taskId == null ? null : whCallTaskMapper.selectById(taskId);
    }

    /**
     * 比率：保留两位小数
     */
    public static BigDecimal rate(long part, long base) {
        if (base <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(part * 100.0 / base).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 金额/计数转 long（聚合列在 JDBC 下可能是 BigDecimal/Long/Integer）
     */
    public static long num(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static double dbl(Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        try {
            return value == null ? 0D : Double.parseDouble(value.toString());
        } catch (NumberFormatException e) {
            return 0D;
        }
    }
}
