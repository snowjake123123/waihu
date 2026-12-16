package com.huake.erp.wh.job;

import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.dao.mapper.WhPostcallTaskMapper;
import com.huake.erp.wh.entity.WhPostcallTask;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhPostcallService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * 通话后处理调度任务。
 *
 * <p>每 10 秒扫一次 PENDING 任务并异步执行；每 5 分钟做一次补偿
 * （RUNNING 超时回收 + FAILED 到点重跑）。定时任务无登录态，
 * 逐个租户显式绑定，避免跨租户读写。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Component
@Slf4j
public class WhPostcallJob {

    @Resource
    private WhPostcallService whPostcallService;

    @Resource
    private WhPostcallTaskMapper whPostcallTaskMapper;

    @Resource
    @Qualifier("postcallAsrExecutor")
    private Executor postcallAsrExecutor;

    @Resource
    @Qualifier("postcallAiExecutor")
    private Executor postcallAiExecutor;

    /**
     * 10 秒扫一次待执行任务。
     */
    @Scheduled(fixedDelayString = "${wh.postcall.dispatch-interval-ms:10000}",
            initialDelayString = "${wh.postcall.dispatch-initial-delay-ms:15000}")
    public void dispatch() {
        for (Long tenantId : listTenantIds()) {
            WhPlatformResolver.bind(tenantId, 0L);
            try {
                List<WhPostcallTask> tasks = whPostcallService.pendingTasks(100);
                for (WhPostcallTask task : tasks) {
                    submit(task, tenantId);
                }
            } catch (Exception e) {
                log.warn("后处理任务扫描失败，tenantId={}：{}", tenantId, e.getMessage());
            } finally {
                WhPlatformResolver.clear();
            }
        }
    }

    /**
     * 5 分钟补偿：RUNNING 超时回收 + FAILED 到点重跑。
     */
    @Scheduled(fixedDelayString = "${wh.postcall.compensate-interval-ms:300000}",
            initialDelayString = "${wh.postcall.compensate-initial-delay-ms:60000}")
    public void compensate() {
        for (Long tenantId : listTenantIds()) {
            WhPlatformResolver.bind(tenantId, 0L);
            try {
                int handled = whPostcallService.compensate();
                if (handled > 0) {
                    log.info("后处理补偿完成：tenantId={} 处理 {} 条", tenantId, handled);
                }
            } catch (Exception e) {
                log.warn("后处理补偿失败，tenantId={}：{}", tenantId, e.getMessage());
            } finally {
                WhPlatformResolver.clear();
            }
        }
    }

    /**
     * 异步执行；队列满时任务保持 PENDING，由下一轮扫描重试。
     */
    private void submit(WhPostcallTask task, Long tenantId) {
        Executor executor = "SUMMARY".equals(task.getStage()) ? postcallAiExecutor : postcallAsrExecutor;
        try {
            executor.execute(() -> {
                WhPlatformResolver.bind(tenantId, 0L);
                try {
                    whPostcallService.executeTask(task);
                } catch (Exception e) {
                    log.warn("后处理任务执行异常，taskId={}：{}", task.getId(), e.getMessage());
                } finally {
                    WhPlatformResolver.clear();
                }
            });
        } catch (RejectedExecutionException e) {
            log.debug("后处理线程池已满，任务保留 PENDING 等待下轮扫描，taskId={}", task.getId());
        }
    }

    /**
     * 取有活跃任务的租户；跨租户查询用忽略上下文包住后立即还原。
     */
    private List<Long> listTenantIds() {
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        TenantIgnoreContext.setIgnore(true);
        try {
            List<Long> tenantIds = whPostcallTaskMapper.selectActiveTenantIds();
            return tenantIds == null ? new ArrayList<>() : tenantIds;
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
            if (!ignoredBefore) {
                TenantIgnoreContext.clear();
            }
        }
    }
}
