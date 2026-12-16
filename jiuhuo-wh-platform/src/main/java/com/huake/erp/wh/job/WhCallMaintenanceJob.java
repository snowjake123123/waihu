package com.huake.erp.wh.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhCallTaskCustomer;
import com.huake.erp.wh.platform.WhPlatformResolver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 通话状态维护任务
 *
 * <p>原实现把 DIALING 僵尸收口放在分页查询里，每翻一页都可能触发一次批量写入，
 * 读接口承担了写职责。现改为独立定时任务，按租户逐个收口，避免跨租户写入。</p>
 *
 * @author mcf
 * @since 2026-12-15
 */
@Component
@Slf4j
public class WhCallMaintenanceJob {

    /** 超过 2 小时仍未收到平台回执，视为僵尸通话 */
    private static final long STALE_MILLIS = 2 * 60 * 60 * 1000L;

    private static final String STATUS_DIALING = "DIALING";

    private static final String STATUS_NO_ANSWER = "NO_ANSWER";

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhCallTaskCustomerMapper whCallTaskCustomerMapper;

    /**
     * 每 10 分钟扫一次僵尸通话
     */
    @Scheduled(fixedDelayString = "${wh.call.stale-scan-interval-ms:600000}",
            initialDelayString = "${wh.call.stale-scan-initial-delay-ms:60000}")
    public void closeStaleDialing() {
        List<Long> tenantIds = listTenantIds();
        if (tenantIds.isEmpty()) {
            return;
        }
        int closed = 0;
        for (Long tenantId : tenantIds) {
            // 定时任务无登录态：显式绑定租户，让租户插件把读写收敛在该租户内
            WhPlatformResolver.bind(tenantId, 0L);
            try {
                closed += closeTenant(tenantId);
            } catch (Exception e) {
                log.warn("僵尸通话收口失败，tenantId={}：{}", tenantId, e.getMessage());
            } finally {
                WhPlatformResolver.clear();
            }
        }
        if (closed > 0) {
            log.info("僵尸通话收口完成：共 {} 条", closed);
        }
    }

    private int closeTenant(Long tenantId) {
        Date threshold = new Date(System.currentTimeMillis() - STALE_MILLIS);
        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallRecord::getStatus, STATUS_DIALING)
                .lt(WhCallRecord::getCallTime, threshold)
                .isNull(WhCallRecord::getCallEndTime);
        List<WhCallRecord> staleList = whCallRecordMapper.selectList(wrapper);
        if (staleList == null || staleList.isEmpty()) {
            return 0;
        }
        String suffix = "；呼叫超时未收到平台回执，自动置为未接通";
        Date now = new Date();
        int closed = 0;
        for (WhCallRecord record : staleList) {
            String remark = record.getRemark();
            String newRemark = remark == null || remark.trim().isEmpty()
                    ? "呼叫超时未收到平台回执，系统自动置为未接通"
                    : remark + suffix;
            // 条件更新：期间若平台回调已写入结果，这次更新不会覆盖
            LambdaUpdateWrapper<WhCallRecord> update = new LambdaUpdateWrapper<>();
            update.eq(WhCallRecord::getId, record.getId())
                    .eq(WhCallRecord::getStatus, STATUS_DIALING)
                    .isNull(WhCallRecord::getCallEndTime)
                    .set(WhCallRecord::getStatus, STATUS_NO_ANSWER)
                    .set(WhCallRecord::getCallEndTime, now)
                    .set(WhCallRecord::getRemark, newRemark)
                    .set(WhCallRecord::getUpdateTime, now);
            closed += whCallRecordMapper.update(null, update);

            LambdaUpdateWrapper<WhCallTaskCustomer> customerUpdate = new LambdaUpdateWrapper<>();
            customerUpdate.eq(WhCallTaskCustomer::getCallRecordId, record.getId())
                    .eq(WhCallTaskCustomer::getDeleteFlag, 0)
                    .set(WhCallTaskCustomer::getDialStatus, "UNREACHED")
                    .set(WhCallTaskCustomer::getUpdateTime, now);
            whCallTaskCustomerMapper.update(null, customerUpdate);
        }
        log.debug("租户 {} 僵尸通话收口 {} 条", tenantId, closed);
        return closed;
    }

    /**
     * 取有待处理记录的租户列表；该查询必须跨租户，用忽略上下文包住后立即还原
     */
    private List<Long> listTenantIds() {
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        TenantIgnoreContext.setIgnore(true);
        try {
            QueryWrapper<WhCallRecord> wrapper = new QueryWrapper<>();
            wrapper.select("DISTINCT tenant_id");
            List<Object> values = whCallRecordMapper.selectObjs(wrapper);
            if (values == null || values.isEmpty()) {
                return new ArrayList<>();
            }
            List<Long> tenantIds = new ArrayList<>(values.size());
            for (Object value : values) {
                if (value != null) {
                    tenantIds.add(Long.valueOf(value.toString()));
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
}
