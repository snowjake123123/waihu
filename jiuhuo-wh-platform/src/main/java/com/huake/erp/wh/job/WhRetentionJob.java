package com.huake.erp.wh.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhConfig;
import com.huake.erp.wh.entity.WhOperationAudit;
import com.huake.erp.wh.entity.WhTranscript;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * 外呼数据保存期到期自动清理任务
 * 对应需求「数据保存期」：
 * 录音 3/6/12 月，转写 3/6/12/72 月，日小结长期保存，到期自动清理。
 * 每天 02:00 执行一次，清理结果写入操作审计。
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
    private WhConfigMapper whConfigMapper;

    @Resource
    private WhOperationAuditMapper whOperationAuditMapper;

    /**
     * 每天 02:00 清理到期录音与转写
     * 定时任务无登录上下文，需忽略租户过滤后跨租户清理
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void purgeExpired() {
        boolean previous = TenantIgnoreContext.isIgnored();
        TenantIgnoreContext.setIgnore(true);
        try {
            int recordingCleared = purgeRecording();
            int transcriptCleared = purgeTranscript();
            if (recordingCleared > 0 || transcriptCleared > 0) {
                WhOperationAudit audit = new WhOperationAudit();
                audit.setBizType(AUDIT_BIZ_TYPE);
                audit.setActionDetail("定时清理：录音 " + recordingCleared + " 条，转写 " + transcriptCleared + " 条");
                audit.setOperateTime(new Date());
                whOperationAuditMapper.insert(audit);
                log.info("外呼保存期清理完成：录音 {} 条，转写 {} 条", recordingCleared, transcriptCleared);
            }
        } finally {
            TenantIgnoreContext.setIgnore(previous);
            if (!previous) {
                TenantIgnoreContext.clear();
            }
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
            record.setRecordingUrl(null);
            whCallRecordMapper.updateById(record);
            cleared++;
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
            transcript.setFullText(null);
            whTranscriptMapper.updateById(transcript);
            cleared++;
        }
        return cleared;
    }

    private int intConfig(String key, int defaultValue) {
        LambdaQueryWrapper<WhConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhConfig::getConfigKey, key).last("limit 1");
        WhConfig config = whConfigMapper.selectOne(wrapper);
        if (config == null || config.getConfigValue() == null || config.getConfigValue().trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(config.getConfigValue().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private Date minusMonths(Date date, int months) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        calendar.add(Calendar.MONTH, -months);
        return calendar.getTime();
    }
}
