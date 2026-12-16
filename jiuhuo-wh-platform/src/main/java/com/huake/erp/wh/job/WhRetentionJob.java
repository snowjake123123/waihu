package com.huake.erp.wh.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhOperationAudit;
import com.huake.erp.wh.entity.WhTranscript;
import com.huake.erp.wh.platform.WhPlatformResolver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * 外呼数据保存期到期自动清理任务
 * 对应需求「数据保存期」：
 * 录音 3/6/12 月，转写 3/6/12/72 月，日小结长期保存，到期自动清理。
 * 每天 02:00 执行一次，清理结果写入操作审计。
 *
 * <p>定时任务没有登录态，过去靠整体关闭租户插件跨租户清理，存在串租户读写风险。
 * 现改为先取租户列表，再逐个绑定 {@code tenant_id} 清理，所有 SQL 都带租户条件。</p>
 *
 * @author mcf
 * @since 2026-11-14
 */
@Slf4j
@Component
public class WhRetentionJob {

    private static final String AUDIT_BIZ_TYPE = "RETENTION_JOB";

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhTranscriptMapper whTranscriptMapper;

    @Resource
    private WhOperationAuditMapper whOperationAuditMapper;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    /**
     * 每天 02:00 清理到期录音与转写
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void purgeExpired() {
        int recordingCleared = 0;
        int transcriptCleared = 0;
        for (Long tenantId : listTenantIds()) {
            // 显式绑定租户：后续查询与更新都由租户插件收敛到该租户
            WhPlatformResolver.bind(tenantId, 0L);
            try {
                recordingCleared += purgeRecording();
                transcriptCleared += purgeTranscript();
            } catch (Exception e) {
                log.warn("保存期清理失败，tenantId={}：{}", tenantId, e.getMessage());
            } finally {
                WhPlatformResolver.clear();
            }
        }
        if (recordingCleared > 0 || transcriptCleared > 0) {
            WhOperationAudit audit = new WhOperationAudit();
            audit.setBizType(AUDIT_BIZ_TYPE);
            audit.setActionDetail("定时清理：录音 " + recordingCleared + " 条，转写 " + transcriptCleared + " 条");
            audit.setOperateTime(new Date());
            whOperationAuditMapper.insert(audit);
            log.info("外呼保存期清理完成：录音 {} 条，转写 {} 条", recordingCleared, transcriptCleared);
        }
    }

    /**
     * 清理到期录音文件地址（保留通话台账本身）
     */
    private int purgeRecording() {
        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.isNotNull(WhCallRecord::getRecordingUrl)
                .isNotNull(WhCallRecord::getRecordingExpire)
                .lt(WhCallRecord::getRecordingExpire, new Date());
        List<WhCallRecord> expired = whCallRecordMapper.selectList(wrapper);
        int cleared = 0;
        for (WhCallRecord record : expired) {
            // updateById 默认不更新 null 字段，必须用 UpdateWrapper 才能真正清空录音地址
            LambdaUpdateWrapper<WhCallRecord> update = new LambdaUpdateWrapper<>();
            update.eq(WhCallRecord::getId, record.getId())
                    .set(WhCallRecord::getRecordingUrl, null)
                    .set(WhCallRecord::getUpdateTime, new Date());
            cleared += whCallRecordMapper.update(null, update);
        }
        return cleared;
    }

    /**
     * 按配置的转写保存期清理转写正文
     */
    private int purgeTranscript() {
        int months = intConfig("transcript.retention.months", 72);
        Date deadline = minusMonths(new Date(), months);
        LambdaQueryWrapper<WhTranscript> wrapper = new LambdaQueryWrapper<>();
        wrapper.isNotNull(WhTranscript::getFullText)
                .lt(WhTranscript::getCreateTime, deadline);
        List<WhTranscript> expired = whTranscriptMapper.selectList(wrapper);
        int cleared = 0;
        for (WhTranscript transcript : expired) {
            LambdaUpdateWrapper<WhTranscript> update = new LambdaUpdateWrapper<>();
            update.eq(WhTranscript::getId, transcript.getId())
                    .set(WhTranscript::getFullText, null)
                    .set(WhTranscript::getUpdateTime, new Date());
            cleared += whTranscriptMapper.update(null, update);
        }
        return cleared;
    }

    private int intConfig(String key, int defaultValue) {
        String value = whPlatformResolver.config(key, String.valueOf(defaultValue));
        try {
            return Integer.parseInt(value.trim());
        } catch (Exception e) {
            return defaultValue;
        }
    }

    /**
     * 取租户列表：这个查询本身需要跨租户，用忽略上下文包住后立即还原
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

    private Date minusMonths(Date date, int months) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        calendar.add(Calendar.MONTH, -months);
        return calendar.getTime();
    }
}
