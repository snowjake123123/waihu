package com.huake.erp.wh.job;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.dao.mapper.WhCallTaskMapper;
import com.huake.erp.wh.dao.mapper.WhSeatMapper;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhSeatService;
import com.huake.erp.wh.service.WhTaskDispatchService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

/**
 * 任务闭环与坐席状态维护任务
 * <p>
 * 1) 到点重试 + DIALING 超时收口
 * 2) 进度快照（整十分钟）
 * 3) 坐席心跳超时下线 / ACW 超时回空闲
 * <p>
 * 定时任务没有登录态：按租户逐条绑定，让租户插件把读写收敛在该租户内。
 *
 * @author mcf
 * @since 2026-12-16
 */
@Component
@Slf4j
public class WhTaskMaintenanceJob {

    @Resource
    private WhTaskDispatchService whTaskDispatchService;

    @Resource
    private WhSeatService whSeatService;

    @Resource
    private WhCallTaskMapper whCallTaskMapper;

    @Resource
    private WhSeatMapper whSeatMapper;

    /**
     * 每分钟扫描到点重试与超时未回执名单
     */
    @Scheduled(fixedDelayString = "${wh.task.retry-scan-interval-ms:60000}",
            initialDelayString = "${wh.task.retry-scan-initial-delay-ms:30000}")
    public void scanRetry() {
        int handled = 0;
        for (Long tenantId : taskTenantIds()) {
            WhPlatformResolver.bind(tenantId, 0L);
            try {
                handled += whTaskDispatchService.scanRetry();
            } catch (Exception e) {
                log.warn("任务重试扫描失败，tenantId={}：{}", tenantId, e.getMessage());
            } finally {
                WhPlatformResolver.clear();
            }
        }
        if (handled > 0) {
            log.info("任务重试扫描完成：处理 {} 条", handled);
        }
    }

    /**
     * 每 5 分钟写一次进度快照（整十分钟对齐，同一时间窗覆盖更新）
     */
    @Scheduled(fixedDelayString = "${wh.task.snapshot-interval-ms:300000}",
            initialDelayString = "${wh.task.snapshot-initial-delay-ms:60000}")
    public void snapshotProgress() {
        int count = 0;
        for (Long tenantId : taskTenantIds()) {
            WhPlatformResolver.bind(tenantId, 0L);
            try {
                count += whTaskDispatchService.snapshotProgress();
            } catch (Exception e) {
                log.warn("任务进度快照失败，tenantId={}：{}", tenantId, e.getMessage());
            } finally {
                WhPlatformResolver.clear();
            }
        }
        if (count > 0) {
            log.debug("任务进度快照完成：{} 个任务", count);
        }
    }

    /**
     * 每 30 秒检查心跳超时与 ACW 超时
     */
    @Scheduled(fixedDelayString = "${wh.seat.state-scan-interval-ms:30000}",
            initialDelayString = "${wh.seat.state-scan-initial-delay-ms:30000}")
    public void scanSeatState() {
        int handled = 0;
        for (Long tenantId : seatTenantIds()) {
            WhPlatformResolver.bind(tenantId, 0L);
            try {
                handled += whSeatService.heartbeatTimeoutScan();
            } catch (Exception e) {
                log.warn("坐席状态扫描失败，tenantId={}：{}", tenantId, e.getMessage());
            } finally {
                WhPlatformResolver.clear();
            }
        }
        if (handled > 0) {
            log.info("坐席状态扫描完成：处理 {} 人", handled);
        }
    }

    private List<Long> taskTenantIds() {
        return distinctTenantIds(() -> {
            QueryWrapper<com.huake.erp.wh.entity.WhCallTask> wrapper = new QueryWrapper<>();
            wrapper.select("DISTINCT tenant_id");
            return whCallTaskMapper.selectObjs(wrapper);
        });
    }

    private List<Long> seatTenantIds() {
        return distinctTenantIds(() -> {
            QueryWrapper<com.huake.erp.wh.entity.WhSeat> wrapper = new QueryWrapper<>();
            wrapper.select("DISTINCT tenant_id");
            return whSeatMapper.selectObjs(wrapper);
        });
    }

    private List<Long> distinctTenantIds(TenantIdQuery query) {
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        TenantIgnoreContext.setIgnore(true);
        try {
            List<Object> values = query.list();
            List<Long> tenantIds = new ArrayList<>();
            if (values != null) {
                for (Object value : values) {
                    if (value != null) {
                        tenantIds.add(Long.valueOf(value.toString()));
                    }
                }
            }
            return tenantIds;
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
            if (!ignoredBefore) {
                TenantIgnoreContext.clear();
            }
        }
    }

    /**
     * 跨租户查租户 id 的小函数接口
     */
    @FunctionalInterface
    private interface TenantIdQuery {
        List<Object> list();
    }
}
