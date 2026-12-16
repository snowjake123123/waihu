package com.huake.erp.wh.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.dao.mapper.WhLineGroupMapper;
import com.huake.erp.wh.dao.mapper.WhLineMapper;
import com.huake.erp.wh.entity.WhLine;
import com.huake.erp.wh.entity.WhLineGroup;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhLineHealthService;
import com.huake.erp.wh.service.WhLineSettings;
import com.huake.erp.wh.service.WhLineSwitchService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 线路健康巡检任务。
 *
 * <p>每 {@code line.probe.interval.sec}（默认 300 秒）执行一次：</p>
 * <ol>
 *     <li>按租户分组拨测启用的线路（TCP 探活，零成本）；</li>
 *     <li>检查心跳超时（超过 2 倍巡检间隔无结果置 OFFLINE）；</li>
 *     <li>对启用中的主备组做自动切换/回切判定。</li>
 * </ol>
 *
 * <p><b>无登录态必须显式绑定租户</b>：每个阶段开始前 {@link WhPlatformResolver#bind}，
 * 结束后 {@link WhPlatformResolver#clear}，避免线程池复用导致跨租户读写（设计 LR5）。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Slf4j
@Component
public class WhLineHealthJob {

    @Resource
    private WhLineSettings whLineSettings;

    @Resource
    private WhLineMapper whLineMapper;

    @Resource
    private WhLineGroupMapper whLineGroupMapper;

    @Resource
    private WhLineHealthService whLineHealthService;

    @Resource
    private WhLineSwitchService whLineSwitchService;

    /**
     * 定时巡检。
     */
    @Scheduled(fixedDelayString = "${wh.line.probe.interval-ms:300000}")
    public void patrol() {
        if (!whLineSettings.probeEnabled()) {
            return;
        }
        int interval = whLineSettings.probeIntervalSec();
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        TenantIgnoreContext.setIgnore(true);
        try {
            probeEnabledLines(interval);
            int offline = whLineHealthService.checkHeartbeatTimeout(interval);
            if (offline > 0) {
                log.warn("线路巡检：{} 条线路心跳超时置为 OFFLINE", offline);
            }
            evaluateGroups();
        } catch (Exception e) {
            log.error("线路巡检任务执行失败：{}", e.getMessage(), e);
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
            if (!ignoredBefore) {
                TenantIgnoreContext.clear();
            }
        }
    }

    /**
     * 按租户分组拨测，保证每组执行前显式绑定租户。
     */
    private void probeEnabledLines(int interval) {
        LambdaQueryWrapper<WhLine> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLine::getStatus, 1).eq(WhLine::getDeleteFlag, 0);
        List<WhLine> lines = whLineMapper.selectList(wrapper);
        if (lines.isEmpty()) {
            return;
        }
        Map<String, List<WhLine>> byTenant = new LinkedHashMap<>();
        for (WhLine line : lines) {
            String key = (line.getTenantId() == null ? 0L : line.getTenantId()) + ":"
                    + (line.getOrgId() == null ? 0L : line.getOrgId());
            byTenant.computeIfAbsent(key, k -> new ArrayList<>()).add(line);
        }
        for (Map.Entry<String, List<WhLine>> entry : byTenant.entrySet()) {
            List<WhLine> group = entry.getValue();
            WhLine first = group.get(0);
            try {
                WhPlatformResolver.bind(first.getTenantId() == null ? 0L : first.getTenantId(),
                        first.getOrgId() == null ? 0L : first.getOrgId());
                List<Long> lineIds = new ArrayList<>();
                for (WhLine line : group) {
                    lineIds.add(line.getId());
                }
                whLineHealthService.probeBatch(lineIds, "TCP", "SCHEDULE", null, "系统巡检", null);
            } catch (Exception e) {
                log.warn("租户 {} 线路巡检失败：{}", first.getTenantId(), e.getMessage());
            } finally {
                WhPlatformResolver.clear();
            }
        }
        log.debug("线路巡检完成：{} 条线路，间隔 {} 秒", lines.size(), interval);
    }

    /**
     * 主备组自动切换/回切判定。
     */
    private void evaluateGroups() {
        LambdaQueryWrapper<WhLineGroup> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineGroup::getStatus, 1).eq(WhLineGroup::getDeleteFlag, 0);
        List<WhLineGroup> groups = whLineGroupMapper.selectList(wrapper);
        for (WhLineGroup group : groups) {
            try {
                WhPlatformResolver.bind(group.getTenantId() == null ? 0L : group.getTenantId(),
                        group.getOrgId() == null ? 0L : group.getOrgId());
                whLineSwitchService.evaluateGroup(group, "SYSTEM");
            } catch (Exception e) {
                log.warn("主备组 {} 自动切换判定失败：{}", group.getGroupCode(), e.getMessage());
            } finally {
                WhPlatformResolver.clear();
            }
        }
    }
}
