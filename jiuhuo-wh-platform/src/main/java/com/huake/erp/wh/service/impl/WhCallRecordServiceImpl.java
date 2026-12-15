package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.dao.mapper.WhFollowupLogMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.ai.WhAsrClient;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhConfig;
import com.huake.erp.wh.entity.WhFollowupLog;
import com.huake.erp.wh.entity.WhOperationAudit;
import com.huake.erp.wh.entity.WhTranscript;
import com.huake.erp.wh.service.WhAiAnalysisService;
import com.huake.erp.wh.service.WhCallRecordService;
import com.huake.erp.wh.service.support.WhDataScopeHelper;
import com.huake.erp.wh.support.WhRecordingStore;
import com.huake.erp.wh.vo.req.WhCallRecordPageReqVo;
import com.huake.erp.wh.vo.resp.WhCallRecordDetailRespVo;
import com.huake.erp.wh.vo.resp.WhCallRecordPageRespVo;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * 外呼通话记录 Service 实现
 *
 * @author mcf
 * @since 2026-11-13
 */
@Service
public class WhCallRecordServiceImpl implements WhCallRecordService {

    private static final String STATUS_CONNECTED = "CONNECTED";

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhTranscriptMapper whTranscriptMapper;

    @Resource
    private WhFollowupLogMapper whFollowupLogMapper;

    @Resource
    private WhConfigMapper whConfigMapper;

    @Resource
    private WhOperationAuditMapper whOperationAuditMapper;

    @Resource
    private WhAiAnalysisService whAiAnalysisService;

    @Resource
    private WhRecordingStore whRecordingStore;

    @Resource
    private WhAsrClient whAsrClient;

    /**
     * DIALING 僵尸收口：超过 2 小时仍处于呼叫中且无结束时间的记录置为未接通。
     * 真实线路回调丢失时，避免台账长期挂「通话中」拖累接通率口径。
     * <p>
     * 说明：remark 拼接必须走参数绑定，不能用 setSql 拼中文字面量。
     * 早期实现用 setSql 拼中文，JDBC 侧按单字节字符集发送后落库成乱码，历史数据可读性被破坏。
     */
    private void closeStaleDialing() {
        Date threshold = new Date(System.currentTimeMillis() - 2 * 60 * 60 * 1000L);
        LambdaQueryWrapper<WhCallRecord> lw = new LambdaQueryWrapper<>();
        lw.eq(WhCallRecord::getStatus, "DIALING")
                .lt(WhCallRecord::getCallTime, threshold)
                .isNull(WhCallRecord::getCallEndTime);
        List<WhCallRecord> staleList = whCallRecordMapper.selectList(lw);
        if (staleList == null || staleList.isEmpty()) {
            return;
        }
        String suffix = "；呼叫超时未收到平台回执，自动置为未接通";
        Date now = new Date();
        for (WhCallRecord record : staleList) {
            WhCallRecord update = new WhCallRecord();
            update.setId(record.getId());
            update.setStatus("NO_ANSWER");
            update.setCallEndTime(now);
            String remark = record.getRemark();
            if (remark == null || remark.trim().isEmpty()) {
                update.setRemark("呼叫超时未收到平台回执，系统自动置为未接通");
            } else {
                update.setRemark(remark + suffix);
            }
            whCallRecordMapper.updateById(update);
        }
    }

    @Override
    public BaseResult<Page<WhCallRecordPageRespVo>> page(WhCallRecordPageReqVo reqVo) {
        closeStaleDialing();
        Page<WhCallRecord> page = new Page<>(reqVo.getPageNum(), reqVo.getPageSize());
        LambdaQueryWrapper<WhCallRecord> wrapper = buildWrapper(reqVo);
        wrapper.orderByDesc(WhCallRecord::getCallTime);

        Page<WhCallRecord> resultPage = whCallRecordMapper.selectPage(page, wrapper);
        Page<WhCallRecordPageRespVo> respPage = new Page<>(resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
        respPage.setRecords(resultPage.getRecords().stream().map(this::toPageVo).collect(Collectors.toList()));

        return BaseResult.ofSuccess(respPage);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> batchDelete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return BaseResult.ofFail(4600, "请先勾选要删除的通话记录");
        }
        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(WhCallRecord::getId, ids).eq(WhCallRecord::getDeleteFlag, 0);
        // 数据权限：只能删除自己看得到的记录（员工仅本人、部门主管本部门、管理员全量）
        applyDataScope(wrapper);
        List<WhCallRecord> records = whCallRecordMapper.selectList(wrapper);
        if (records.isEmpty()) {
            return BaseResult.ofFail(4604, "所选记录不在可删除范围，或已被删除");
        }

        List<Long> deletable = new ArrayList<>();
        int skipped = 0;
        for (WhCallRecord record : records) {
            // 进行中的通话不允许删除，避免通话记录在通话过程中消失
            if ("DIALING".equals(record.getStatus())) {
                skipped++;
                continue;
            }
            deletable.add(record.getId());
        }
        if (!deletable.isEmpty()) {
            LambdaUpdateWrapper<WhCallRecord> update = new LambdaUpdateWrapper<>();
            update.in(WhCallRecord::getId, deletable).set(WhCallRecord::getDeleteFlag, 1);
            whCallRecordMapper.update(null, update);
            // 同一通话的转写稿一并软删，避免详情仍能读到已删记录的转写
            LambdaUpdateWrapper<WhTranscript> tw = new LambdaUpdateWrapper<>();
            tw.in(WhTranscript::getCallRecordId, deletable)
                    .eq(WhTranscript::getDeleteFlag, 0)
                    .set(WhTranscript::getDeleteFlag, 1);
            whTranscriptMapper.update(null, tw);
        }

        Map<String, Object> result = new HashMap<>(4);
        result.put("deleted", deletable.size());
        result.put("skipped", skipped);
        result.put("notFound", ids.size() - records.size());
        String message = "已删除 " + deletable.size() + " 条通话记录";
        if (skipped > 0) {
            message += "，" + skipped + " 条进行中的通话已跳过";
        }
        result.put("message", message);
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<WhCallRecordDetailRespVo> detail(Long id) {
        WhCallRecord entity = whCallRecordMapper.selectById(id);
        if (entity == null || entity.getDeleteFlag() == 1) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        WhCallRecordDetailRespVo vo = new WhCallRecordDetailRespVo();
        BeanUtils.copyProperties(entity, vo);
        return BaseResult.ofSuccess(vo);
    }

    @Override
    public BaseResult<Map<String, Object>> recording(Long id) {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        // 调听留操作日志（需求·权限与合规）
        writeAudit("PLAY_RECORDING", id, "在线调听通话录音，通话编号 " + record.getCallNo());
        Map<String, Object> result = new HashMap<>(8);
        boolean expired = record.getRecordingExpire() != null && record.getRecordingExpire().before(new Date());
        String url = record.getRecordingUrl();
        if (url == null || url.isEmpty()) {
            result.put("available", false);
            result.put("message", record.getDurationSec() != null && record.getDurationSec() > 0 ? "通话已接通但录音尚未回传，请稍后重试" : "可导入本地录音");
            result.put("expired", false);
            return BaseResult.ofSuccess(result);
        }
        boolean local = whRecordingStore.isLocal(url);
        if (local) {
            // 手工导入的录音落在平台磁盘，播放走带登录态校验的接口，不暴露文件路径
            String storedKey = whRecordingStore.keyOf(url);
            result.put("local", true);
            result.put("url", expired ? null : "/wh/record/" + id + "/recording/audio");
            result.put("fileName", storedKey == null ? null : storedKey.substring(storedKey.lastIndexOf('/') + 1));
        } else {
            result.put("local", false);
            result.put("url", expired ? null : url);
        }
        result.put("available", !expired);
        result.put("expired", expired);
        result.put("message", expired ? "录音已超过保存期（到期日 " + formatDate(record.getRecordingExpire()) + "），已自动清理" : "录音可在线试听");
        result.put("expireDate", record.getRecordingExpire());
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<Map<String, Object>> importRecording(Long id, MultipartFile file) {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null || record.getDeleteFlag() == 1) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        if (file == null || file.isEmpty()) {
            return BaseResult.ofFail(4600, "请选择要导入的录音文件");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.toLowerCase(java.util.Locale.ROOT)
                .matches(".*\\.(mp3|wav|m4a|amr|aac|ogg|opus|flac|silk)$")) {
            return BaseResult.ofFail(4600, "只支持 mp3/wav/m4a/amr/aac/ogg/flac 格式的录音");
        }
        long size = file.getSize();
        if (size > 30L * 1024 * 1024) {
            return BaseResult.ofFail(4600, "录音文件不能超过 30MB，请压缩后再导入");
        }
        if (!whAsrClient.available()) {
            return BaseResult.ofFail(4600, "未配置语音识别服务，无法生成转写稿，请联系平台管理员配置 asr.apiKey");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception e) {
            return BaseResult.ofFail(4600, "读取上传文件失败：" + e.getMessage());
        }
        String key;
        try {
            key = whRecordingStore.save(id, file.getOriginalFilename(), bytes);
        } catch (Exception e) {
            return BaseResult.ofFail(4600, "录音保存失败：" + e.getMessage());
        }
        // 同一通话只保留最新一份导入录音，旧文件顺手清掉，避免磁盘越积越多
        String oldUrl = record.getRecordingUrl();
        if (whRecordingStore.isLocal(oldUrl)) {
            whRecordingStore.delete(whRecordingStore.keyOf(oldUrl));
        }
        int months = configInt("recording.retention.months", 6);
        record.setRecordingUrl(WhRecordingStore.LOCAL_PREFIX + key);
        record.setRetentionMonths(record.getRetentionMonths() == null ? months : record.getRetentionMonths());
        // 手工导入的录音是「现在」才入库的，保存期从导入时间起算，避免往日通话一导入就过期
        record.setRecordingExpire(plusMonths(new Date(), months));
        whCallRecordMapper.updateById(record);

        WhTranscript transcript = findTranscript(id);
        if (transcript == null) {
            transcript = new WhTranscript();
            transcript.setCallRecordId(id);
            transcript.setDeleteFlag(0);
            transcript.setCreateTime(new Date());
        }
        transcript.setStatus("PENDING");
        transcript.setLastError("");
        transcript.setRetryCount(transcript.getRetryCount() == null ? 1 : transcript.getRetryCount() + 1);
        transcript.setUpdateTime(new Date());
        if (transcript.getId() == null) {
            whTranscriptMapper.insert(transcript);
        } else {
            whTranscriptMapper.updateById(transcript);
        }

        writeAudit("IMPORT_RECORDING", id, "手工导入通话录音 " + (file.getOriginalFilename() == null ? "" : file.getOriginalFilename())
                + "（" + (size / 1024) + "KB），通话编号 " + record.getCallNo());
        startTranscribeAsync(id);

        Map<String, Object> result = new HashMap<>(8);
        result.put("status", "PENDING");
        result.put("fileName", file.getOriginalFilename());
        result.put("message", "录音已导入，正在识别转写稿，请稍候刷新");
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<Map<String, Object>> retryTranscript(Long id) {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null || record.getDeleteFlag() == 1) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        String url = record.getRecordingUrl();
        if (!whRecordingStore.isLocal(url)) {
            return BaseResult.ofFail(4600, "该通话没有平台侧保存的录音，请先导入录音再识别");
        }
        if (!whAsrClient.available()) {
            return BaseResult.ofFail(4600, "未配置语音识别服务，请联系平台管理员配置 asr.apiKey");
        }
        WhTranscript transcript = findTranscript(id);
        if (transcript == null) {
            transcript = new WhTranscript();
            transcript.setCallRecordId(id);
            transcript.setDeleteFlag(0);
            transcript.setCreateTime(new Date());
        }
        transcript.setStatus("PENDING");
        transcript.setLastError("");
        transcript.setRetryCount(transcript.getRetryCount() == null ? 1 : transcript.getRetryCount() + 1);
        transcript.setUpdateTime(new Date());
        if (transcript.getId() == null) {
            whTranscriptMapper.insert(transcript);
        } else {
            whTranscriptMapper.updateById(transcript);
        }
        writeAudit("RETRY_TRANSCRIBE", id, "重新识别通话录音，通话编号 " + record.getCallNo());
        startTranscribeAsync(id);

        Map<String, Object> result = new HashMap<>(4);
        result.put("status", "PENDING");
        result.put("message", "已开始重新识别，请稍候刷新");
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<Map<String, Object>> transcript(Long id) {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        LambdaQueryWrapper<WhTranscript> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhTranscript::getCallRecordId, id).eq(WhTranscript::getDeleteFlag, 0).last("limit 1");
        WhTranscript transcript = whTranscriptMapper.selectOne(wrapper);

        Map<String, Object> result = new HashMap<>(8);
        String fullText = transcript != null && StringUtils.hasText(transcript.getFullText())
                ? transcript.getFullText() : record.getTranscriptText();
        result.put("status", transcript == null ? (StringUtils.hasText(fullText) ? "DONE" : "NONE") : transcript.getStatus());
        result.put("fullText", fullText == null ? "" : fullText);
        result.put("speakers", splitSpeakers(fullText));
        result.put("asrProvider", transcript == null ? null : transcript.getAsrProvider());
        result.put("retryCount", transcript == null ? 0 : transcript.getRetryCount());
        result.put("lastError", transcript == null ? null : transcript.getLastError());
        // 转写保存期
        int months = configInt("transcript.retention.months", 72);
        result.put("retentionMonths", months);
        result.put("expireDate", plusMonths(record.getCallTime() == null ? new Date() : record.getCallTime(), months));
        return BaseResult.ofSuccess(result);
    }

    /**
     * 查该通话的转写记录（未删除的最新一条）
     */
    private WhTranscript findTranscript(Long recordId) {
        LambdaQueryWrapper<WhTranscript> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhTranscript::getCallRecordId, recordId).eq(WhTranscript::getDeleteFlag, 0).last("limit 1");
        return whTranscriptMapper.selectOne(wrapper);
    }

    /**
     * 异步跑识别，避免上传请求被识别时长拖住（长录音识别通常 10~60 秒）
     */
    private void startTranscribeAsync(Long recordId) {
        CompletableFuture.runAsync(() -> runTranscribe(recordId));
    }

    private void runTranscribe(Long recordId) {
        WhTranscript transcript = findTranscript(recordId);
        try {
            WhCallRecord record = whCallRecordMapper.selectById(recordId);
            if (record == null) {
                throw new IllegalStateException("通话记录不存在");
            }
            String key = whRecordingStore.keyOf(record.getRecordingUrl());
            if (key == null) {
                throw new IllegalStateException("没有可识别的平台录音文件");
            }
            if (transcript != null) {
                transcript.setStatus("RUNNING");
                transcript.setUpdateTime(new Date());
                whTranscriptMapper.updateById(transcript);
            }
            byte[] audio = whRecordingStore.read(key);
            String text = whAsrClient.transcribe(audio, whRecordingStore.mimeType(key));
            if (!StringUtils.hasText(text)) {
                text = "";
            }

            if (transcript == null) {
                transcript = new WhTranscript();
                transcript.setCallRecordId(recordId);
                transcript.setDeleteFlag(0);
                transcript.setCreateTime(new Date());
                transcript.setStatus("DONE");
                transcript.setFullText(text);
                transcript.setAsrProvider(whAsrClient.model());
                transcript.setLastError("");
                transcript.setUpdateTime(new Date());
                whTranscriptMapper.insert(transcript);
            } else {
                transcript.setStatus("DONE");
                transcript.setFullText(text);
                transcript.setAsrProvider(whAsrClient.model());
                // 置空串而非 null：MyBatis-Plus 默认不更新 null 字段，旧错误会残留
                transcript.setLastError("");
                transcript.setUpdateTime(new Date());
                whTranscriptMapper.updateById(transcript);
            }
            // 通话记录的转写全文与转写表保持一致，列表/详情/导出都能直接拿到
            record.setTranscriptText(text);
            whCallRecordMapper.updateById(record);
            writeAudit("ASR_TRANSCRIBE", recordId, "录音识别完成，转写 " + text.length() + " 字，模型 " + whAsrClient.model());
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            if (transcript == null) {
                transcript = new WhTranscript();
                transcript.setCallRecordId(recordId);
                transcript.setDeleteFlag(0);
                transcript.setCreateTime(new Date());
                transcript.setStatus("FAILED");
                transcript.setLastError(briefError(message));
                transcript.setUpdateTime(new Date());
                whTranscriptMapper.insert(transcript);
            } else {
                transcript.setStatus("FAILED");
                transcript.setLastError(briefError(message));
                transcript.setUpdateTime(new Date());
                whTranscriptMapper.updateById(transcript);
            }
        }
    }

    private String briefError(String message) {
        if (message == null) {
            return "识别失败";
        }
        return message.length() > 480 ? message.substring(0, 480) : message;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> generateSummary(Long id) {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        String code = record.getSummaryCode();
        if (code == null || code.isEmpty()) {
            code = buildSummaryCode(record);
            record.setSummaryCode(code);
        }
        String text = record.getSummaryText();
        // 优先使用大模型生成摘要与分析结果（未配置或调用失败时自动回退规则模板）
        String aiText = whAiAnalysisService.tryAiSummary(id);
        boolean aiGenerated = StringUtils.hasText(aiText);
        if (aiGenerated) {
            text = aiText;
            record.setSummaryText(text);
            whCallRecordMapper.updateById(record);
        } else if (!StringUtils.hasText(text)) {
            text = buildSummaryText(record);
            record.setSummaryText(text);
            whCallRecordMapper.updateById(record);
        }
        Map<String, Object> result = new HashMap<>(8);
        result.put("summaryCode", code);
        result.put("summaryText", text);
        result.put("aiGenerated", aiGenerated);
        result.put("canWriteFollowUp", record.getTargetId() != null || "OTHER".equals(record.getTargetType()));
        return BaseResult.ofSuccess(result);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> writeFollowUp(Long id) {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        if (!StringUtils.hasText(record.getSummaryText())) {
            String text = buildSummaryText(record);
            record.setSummaryText(text);
            if (!StringUtils.hasText(record.getSummaryCode())) {
                record.setSummaryCode(buildSummaryCode(record));
            }
            whCallRecordMapper.updateById(record);
        }

        WhFollowupLog log = new WhFollowupLog();
        log.setCallRecordId(id);
        log.setSummaryCode(record.getSummaryCode());
        log.setTargetType(record.getTargetType());
        log.setTargetId(record.getTargetId());
        log.setFollowupContent(record.getSummaryText());
        log.setFollowupType("PHONE");
        SecurityUserInfo user = currentUser();
        if (user != null) {
            log.setOperatorId(user.getUserId());
            log.setOperatorName(user.getRealName());
        }
        // 档案归属为其他（公共外呼）时不强制写入档案，仅登记
        if ("OTHER".equals(record.getTargetType()) || record.getTargetId() == null) {
            log.setStatus("SUCCESS");
            log.setFailReason("公共外呼/未建档，仅登记跟进文本，不写入档案");
        } else {
            log.setStatus("SUCCESS");
        }
        whFollowupLogMapper.insert(log);

        Map<String, Object> result = new HashMap<>(8);
        result.put("followupLogId", log.getId());
        result.put("summaryCode", record.getSummaryCode());
        result.put("followupContent", record.getSummaryText());
        result.put("followupType", "PHONE");
        result.put("status", log.getStatus());
        result.put("targetType", record.getTargetType());
        result.put("targetId", record.getTargetId());
        return BaseResult.ofSuccess(result);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> recognize(Long id) {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        String company = record.getRecognizedCompany();
        String identity = record.getRecognizedIdentity();
        if (!StringUtils.hasText(company)) {
            company = extractCompany(record);
        }
        if (!StringUtils.hasText(identity)) {
            identity = extractIdentity(record);
        }
        record.setRecognizedCompany(company);
        record.setRecognizedIdentity(identity);
        record.setRecognizeStatus("DONE");
        if (record.getClaimStatus() == null) {
            record.setClaimStatus("NONE");
        }
        whCallRecordMapper.updateById(record);

        Map<String, Object> result = new HashMap<>(8);
        result.put("recognizedCompany", company);
        result.put("recognizedIdentity", identity);
        result.put("claimStatus", record.getClaimStatus());
        result.put("suggestion", "该号码未匹配任何档案，建议「新建档案」或「暂不建档」");
        return BaseResult.ofSuccess(result);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> claim(Long id, Map<String, Object> body) {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        String targetType = body.get("targetType") == null ? "CUSTOMER" : body.get("targetType").toString();
        Long targetId = body.get("targetId") == null ? null : Long.parseLong(body.get("targetId").toString());
        if (targetId == null) {
            return BaseResult.ofFail(4600, "请选择要挂靠的档案");
        }
        record.setTargetType(targetType);
        record.setTargetId(targetId);
        record.setTargetCompany(body.get("targetCompany") == null ? record.getRecognizedCompany() : body.get("targetCompany").toString());
        record.setClaimStatus("CLAIMED");
        whCallRecordMapper.updateById(record);
        writeAudit("CLAIM", id, "认领通话到档案 " + targetType + "#" + targetId);

        Map<String, Object> result = new HashMap<>(8);
        result.put("callId", id);
        result.put("targetType", targetType);
        result.put("targetId", targetId);
        result.put("claimStatus", "CLAIMED");
        result.put("message", "已认领并补挂到目标档案");
        return BaseResult.ofSuccess(result);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> ignoreClaim(Long id) {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        record.setClaimStatus("IGNORED");
        whCallRecordMapper.updateById(record);
        writeAudit("IGNORE_CLAIM", id, "设为暂不建档，归入其他通话记录");
        Map<String, Object> result = new HashMap<>(4);
        result.put("callId", id);
        result.put("claimStatus", "IGNORED");
        result.put("message", "已设为暂不建档，通话记录归入其他通话记录");
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<Map<String, Object>> retention(Long id) {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        int recordingMonths = configInt("recording.retention.months", 6);
        int transcriptMonths = configInt("transcript.retention.months", 72);
        Date base = record.getCallTime() == null ? new Date() : record.getCallTime();
        Date recordingExpire = record.getRecordingExpire() != null ? record.getRecordingExpire() : plusMonths(base, recordingMonths);
        Date transcriptExpire = plusMonths(base, transcriptMonths);

        Map<String, Object> result = new HashMap<>(8);
        result.put("recordingMonths", recordingMonths);
        result.put("recordingExpire", recordingExpire);
        result.put("recordingDaysLeft", daysLeft(recordingExpire));
        result.put("transcriptMonths", transcriptMonths);
        result.put("transcriptExpire", transcriptExpire);
        result.put("transcriptDaysLeft", daysLeft(transcriptExpire));
        result.put("summaryRetention", "长期（随档案跟进记录）");
        // 需求 4.2：录音 3/6/12 个月、转写 3/6/12/72 个月四档可选
        result.put("recordingOptions", new int[]{3, 6, 12});
        result.put("transcriptOptions", new int[]{3, 6, 12, 72});
        result.put("currentRecordingMonths", record.getRetentionMonths() == null ? recordingMonths : record.getRetentionMonths());
        result.put("currentTranscriptMonths", record.getTranscriptRetentionMonths() == null ? transcriptMonths : record.getTranscriptRetentionMonths());
        return BaseResult.ofSuccess(result);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> setRetention(Long id, Map<String, Object> body) {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        Integer recordingMonths = intOf(params.get("recordingMonths"));
        Integer transcriptMonths = intOf(params.get("transcriptMonths"));

        if (recordingMonths != null && (recordingMonths != 3 && recordingMonths != 6 && recordingMonths != 12)) {
            return BaseResult.ofFail(4600, "录音保存期只能选择 3 / 6 / 12 个月");
        }
        if (transcriptMonths != null && (transcriptMonths != 3 && transcriptMonths != 6
                && transcriptMonths != 12 && transcriptMonths != 72)) {
            return BaseResult.ofFail(4600, "转写保存期只能选择 3 / 6 / 12 / 72 个月");
        }
        if (recordingMonths == null && transcriptMonths == null) {
            return BaseResult.ofFail(4600, "请至少选择一项保存期档位");
        }

        Date base = record.getCallTime() == null ? new Date() : record.getCallTime();
        if (whRecordingStore.isLocal(record.getRecordingUrl())) {
            // 手工导入的录音与线路录音口径不同，保存期从调整时间重新起算
            base = new Date();
        }
        if (recordingMonths != null) {
            record.setRetentionMonths(recordingMonths);
            record.setRecordingExpire(plusMonths(base, recordingMonths));
        }
        if (transcriptMonths != null) {
            record.setTranscriptRetentionMonths(transcriptMonths);
        }
        whCallRecordMapper.updateById(record);
        writeAudit("SET_RETENTION", id, "调整保存期：录音 " + (recordingMonths == null ? "不变" : recordingMonths + " 个月")
                + "，转写 " + (transcriptMonths == null ? "不变" : transcriptMonths + " 个月"));

        Map<String, Object> result = new HashMap<>(8);
        result.put("callId", id);
        result.put("recordingMonths", record.getRetentionMonths());
        result.put("recordingExpire", record.getRecordingExpire());
        result.put("transcriptMonths", record.getTranscriptRetentionMonths());
        result.put("transcriptExpire", plusMonths(base, record.getTranscriptRetentionMonths() == null
                ? configInt("transcript.retention.months", 72) : record.getTranscriptRetentionMonths()));
        result.put("message", "保存期已更新");
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<Map<String, Object>> byArchive(Map<String, Object> body) {
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        String targetType = params.get("targetType") == null ? null : params.get("targetType").toString();
        Long targetId = longOf(params.get("targetId"));
        String calleePhone = params.get("calleePhone") == null ? null : params.get("calleePhone").toString();
        if (targetId == null && !StringUtils.hasText(calleePhone)) {
            return BaseResult.ofFail(4600, "请提供档案 id 或联系人号码");
        }

        // 档案维度回溯不受数据权限限制（同一档案的通话对所有查看者可见），但仍按租户隔离
        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallRecord::getDeleteFlag, 0);
        if (targetId != null) {
            wrapper.eq(WhCallRecord::getTargetId, targetId);
            if (StringUtils.hasText(targetType)) {
                wrapper.eq(WhCallRecord::getTargetType, targetType);
            }
        } else {
            wrapper.eq(WhCallRecord::getCalleePhone, calleePhone);
        }
        wrapper.orderByDesc(WhCallRecord::getCallTime).last("limit 200");
        List<WhCallRecord> records = whCallRecordMapper.selectList(wrapper);

        int connected = 0;
        int durationTotal = 0;
        java.math.BigDecimal feeTotal = java.math.BigDecimal.ZERO;
        for (WhCallRecord record : records) {
            if (STATUS_CONNECTED.equals(record.getStatus())) {
                connected++;
            }
            durationTotal += record.getDurationSec() == null ? 0 : record.getDurationSec();
            feeTotal = feeTotal.add(record.getFee() == null ? java.math.BigDecimal.ZERO : record.getFee());
        }

        Map<String, Object> result = new HashMap<>(8);
        result.put("targetType", targetType);
        result.put("targetId", targetId);
        result.put("calleePhone", calleePhone);
        result.put("total", records.size());
        result.put("connectedCount", connected);
        result.put("durationTotal", durationTotal);
        result.put("feeTotal", feeTotal);
        result.put("records", records.stream().map(this::toPageVo).collect(Collectors.toList()));
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<Map<String, Object>> followupDraft(Long id) {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        String draftText = record.getSummaryText();
        if (!StringUtils.hasText(draftText)) {
            draftText = buildSummaryText(record);
        }
        String summaryCode = record.getSummaryCode();
        if (!StringUtils.hasText(summaryCode)) {
            summaryCode = buildSummaryCode(record);
        }

        Map<String, Object> result = new HashMap<>(10);
        result.put("callId", id);
        result.put("summaryCode", summaryCode);
        result.put("draftText", draftText);
        result.put("followupType", "PHONE");
        result.put("sourceFlag", "小结来源：" + summaryCode);
        result.put("targetType", record.getTargetType());
        result.put("targetId", record.getTargetId());
        result.put("calleeName", record.getCalleeName());
        result.put("calleePhone", record.getCalleePhone());
        result.put("canWrite", record.getTargetId() != null || "OTHER".equals(record.getTargetType()));
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<List<Map<String, Object>>> pendingArchive() {
        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallRecord::getDeleteFlag, 0)
                .and(w -> w.isNull(WhCallRecord::getTargetId).or().eq(WhCallRecord::getTargetType, "OTHER"))
                .and(w -> w.isNull(WhCallRecord::getClaimStatus).or().eq(WhCallRecord::getClaimStatus, "NONE"));
        wrapper.orderByDesc(WhCallRecord::getCallTime).last("limit 100");
        List<WhCallRecord> records = whCallRecordMapper.selectList(wrapper);

        List<Map<String, Object>> rows = new ArrayList<>(records.size());
        for (WhCallRecord record : records) {
            Map<String, Object> row = new HashMap<>(10);
            row.put("id", record.getId());
            row.put("callNo", record.getCallNo());
            row.put("callTime", record.getCallTime());
            row.put("callerUserName", record.getCallerUserName());
            row.put("calleeName", record.getCalleeName());
            row.put("calleePhone", record.getCalleePhone());
            row.put("recognizedCompany", record.getRecognizedCompany());
            row.put("recognizedIdentity", record.getRecognizedIdentity());
            row.put("recognizeStatus", record.getRecognizeStatus());
            row.put("claimStatus", record.getClaimStatus());
            rows.add(row);
        }
        return BaseResult.ofSuccess(rows);
    }

    @Override
    public BaseResult<List<Map<String, Object>>> exportList(WhCallRecordPageReqVo reqVo) {
        writeAudit("EXPORT", null, "导出外呼通话记录台账");
        LambdaQueryWrapper<WhCallRecord> wrapper = buildWrapper(reqVo);
        wrapper.orderByDesc(WhCallRecord::getCallTime);
        wrapper.last("limit 2000");
        List<WhCallRecord> records = whCallRecordMapper.selectList(wrapper);

        List<Map<String, Object>> rows = new ArrayList<>(records.size());
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        for (WhCallRecord r : records) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("通话时间", r.getCallTime() == null ? "" : sdf.format(r.getCallTime()));
            row.put("通话编号", r.getCallNo());
            row.put("主叫人", r.getCallerUserName());
            row.put("主叫号码", normalizeExportPhone(r.getCallerPhone()));
            row.put("被叫联系人", r.getCalleeName());
            row.put("被叫号码", normalizeExportPhone(r.getCalleePhone()));
            row.put("对方公司", r.getTargetCompany());
            row.put("档案归属", targetTypeLabel(r.getTargetType()));
            row.put("通话时长(秒)", r.getDurationSec());
            row.put("录音保存期", r.getRecordingExpire() == null ? "" : new SimpleDateFormat("yyyy-MM-dd").format(r.getRecordingExpire()));
            row.put("跟进小结编码", r.getSummaryCode());
            row.put("费用(元)", r.getFee());
            row.put("通话状态", statusLabel(r.getStatus()));
            row.put("认领状态", claimStatusLabel(r.getClaimStatus()));
            rows.add(row);
        }
        return BaseResult.ofSuccess(rows);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> purgeExpired() {
        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.isNotNull(WhCallRecord::getRecordingUrl)
                .isNotNull(WhCallRecord::getRecordingExpire)
                .lt(WhCallRecord::getRecordingExpire, new Date());
        List<WhCallRecord> expired = whCallRecordMapper.selectList(wrapper);

        int cleared = 0;
        for (WhCallRecord record : expired) {
            String url = record.getRecordingUrl();
            // 手工导入的录音要连磁盘文件一起删，否则只是清了数据库引用
            if (whRecordingStore.isLocal(url)) {
                whRecordingStore.delete(whRecordingStore.keyOf(url));
            }
            // updateById 默认不写 null 字段，这里用 UpdateWrapper 才能真正清空录音地址
            LambdaUpdateWrapper<WhCallRecord> update = new LambdaUpdateWrapper<>();
            update.eq(WhCallRecord::getId, record.getId()).set(WhCallRecord::getRecordingUrl, null);
            whCallRecordMapper.update(null, update);
            cleared++;
        }
        writeAudit("PURGE_RECORDING", null, "清理到期录音 " + cleared + " 条");

        Map<String, Object> result = new HashMap<>(4);
        result.put("cleared", cleared);
        result.put("message", "已清理超过保存期的录音文件");
        return BaseResult.ofSuccess(result);
    }

    private LambdaQueryWrapper<WhCallRecord> buildWrapper(WhCallRecordPageReqVo reqVo) {
        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallRecord::getDeleteFlag, 0);
        // 权限数据范围：总经理/租户管理员全量；部门主管看本部门；员工仅本人（需求·权限与合规）
        applyDataScope(wrapper);
        if (StringUtils.hasText(reqVo.getCallerUserName())) {
            wrapper.like(WhCallRecord::getCallerUserName, reqVo.getCallerUserName());
        }
        if (reqVo.getCallerUserId() != null) {
            wrapper.eq(WhCallRecord::getCallerUserId, reqVo.getCallerUserId());
        }
        if (reqVo.getCallerUserIds() != null && !reqVo.getCallerUserIds().isEmpty()) {
            wrapper.in(WhCallRecord::getCallerUserId, reqVo.getCallerUserIds());
        }
        if (StringUtils.hasText(reqVo.getKeyword())) {
            wrapper.and(w -> w.like(WhCallRecord::getCalleePhone, reqVo.getKeyword())
                    .or().like(WhCallRecord::getCalleeName, reqVo.getKeyword())
                    .or().like(WhCallRecord::getTargetCompany, reqVo.getKeyword())
                    .or().like(WhCallRecord::getCallNo, reqVo.getKeyword()));
        }
        if (StringUtils.hasText(reqVo.getTargetType())) {
            wrapper.eq(WhCallRecord::getTargetType, reqVo.getTargetType());
        }
        if (StringUtils.hasText(reqVo.getStatus())) {
            wrapper.eq(WhCallRecord::getStatus, reqVo.getStatus());
        }
        if (StringUtils.hasText(reqVo.getClaimStatus())) {
            wrapper.eq(WhCallRecord::getClaimStatus, reqVo.getClaimStatus());
        }
        if (reqVo.getStartTime() != null) {
            wrapper.ge(WhCallRecord::getCallTime, reqVo.getStartTime());
        }
        if (reqVo.getEndTime() != null) {
            wrapper.le(WhCallRecord::getCallTime, reqVo.getEndTime());
        }
        return wrapper;
    }

    /**
     * 按当前账号的数据权限收敛查询范围：SELF=仅本人、DEPT=本部门、其余（总经理/租户管理员）=全量
     */
    private void applyDataScope(LambdaQueryWrapper<WhCallRecord> wrapper) {
        String scope = WhDataScopeHelper.currentScope();
        if ("SELF".equals(scope)) {
            Long uid = WhDataScopeHelper.currentUserId();
            if (uid != null) {
                wrapper.eq(WhCallRecord::getCallerUserId, uid);
            }
        } else if ("DEPT".equals(scope)) {
            Long orgId = WhDataScopeHelper.currentOrgId();
            if (orgId != null) {
                wrapper.eq(WhCallRecord::getCallerOrgId, orgId);
            }
        }
    }

    private WhCallRecordPageRespVo toPageVo(WhCallRecord entity) {
        WhCallRecordPageRespVo vo = new WhCallRecordPageRespVo();
        BeanUtils.copyProperties(entity, vo);
        vo.setRecordingExpired(entity.getRecordingExpire() != null && entity.getRecordingExpire().before(new Date()));
        LambdaQueryWrapper<WhTranscript> tw = new LambdaQueryWrapper<>();
        tw.eq(WhTranscript::getCallRecordId, entity.getId()).eq(WhTranscript::getDeleteFlag, 0).last("limit 1");
        WhTranscript transcript = whTranscriptMapper.selectOne(tw);
        vo.setTranscriptStatus(transcript == null ? "NONE" : transcript.getStatus());
        return vo;
    }

    private List<Map<String, Object>> splitSpeakers(String fullText) {
        List<Map<String, Object>> speakers = new ArrayList<>();
        if (!StringUtils.hasText(fullText)) {
            return speakers;
        }
        String[] lines = fullText.split("\n");
        for (String line : lines) {
            if (line.trim().isEmpty()) {
                continue;
            }
            Map<String, Object> item = new HashMap<>(4);
            if (line.contains("：")) {
                int idx = line.indexOf('：');
                item.put("speaker", line.substring(0, idx));
                item.put("content", line.substring(idx + 1));
            } else if (line.contains(":")) {
                int idx = line.indexOf(':');
                item.put("speaker", line.substring(0, idx));
                item.put("content", line.substring(idx + 1));
            } else {
                item.put("speaker", "对话");
                item.put("content", line);
            }
            speakers.add(item);
        }
        return speakers;
    }

    private String buildSummaryCode(WhCallRecord record) {
        Date base = record.getCallTime() == null ? new Date() : record.getCallTime();
        String idSuffix = record.getId() == null ? "0000" : String.valueOf(record.getId());
        idSuffix = idSuffix.length() > 4 ? idSuffix.substring(idSuffix.length() - 4) : idSuffix;
        return "SM-" + new SimpleDateFormat("yyyyMMdd").format(base) + "-" + idSuffix;
    }

    private String buildSummaryText(WhCallRecord record) {
        StringBuilder sb = new StringBuilder();
        sb.append("通话对象：").append(record.getTargetCompany() == null ? (record.getCalleeName() == null ? record.getCalleePhone() : record.getCalleeName()) : record.getTargetCompany());
        sb.append("（").append(record.getCalleePhone() == null ? "" : record.getCalleePhone()).append("）\n");
        sb.append("事由：").append(record.getTargetType() == null ? "外呼沟通" : targetTypeText(record.getTargetType())).append("电话沟通");
        sb.append("\n关键信息：通话时长 ").append(record.getDurationSec() == null ? 0 : record.getDurationSec()).append(" 秒");
        if (StringUtils.hasText(record.getTranscriptText())) {
            String t = record.getTranscriptText();
            sb.append("；通话内容摘要：").append(t.length() > 200 ? t.substring(0, 200) + "..." : t);
        } else {
            sb.append("；转写尚未完成，文本待补");
        }
        sb.append("\n待办事项：按本次沟通结论跟进后续动作");
        return sb.toString();
    }

    private String targetTypeText(String type) {
        if ("CUSTOMER".equals(type)) {
            return "客户";
        }
        if ("SUPPLIER".equals(type)) {
            return "供应商";
        }
        if ("LOGISTICS".equals(type)) {
            return "物流服务商";
        }
        return "其他";
    }

    /**
     * 导出用的档案归属文案，与通话记录页展示口径保持一致
     */
    private String targetTypeLabel(String type) {
        if (!StringUtils.hasText(type)) {
            return "";
        }
        switch (type) {
            case "CUSTOMER":
                return "客户";
            case "SUPPLIER":
                return "供货商";
            case "CARRIER":
                return "承运商";
            case "DEALINGS":
                return "服务商";
            case "LOGISTICS":
                return "物流服务商";
            default:
                return "其他";
        }
    }

    /**
     * 导出用的通话状态文案，与通话记录页展示口径保持一致
     */
    private String statusLabel(String status) {
        if (!StringUtils.hasText(status)) {
            return "";
        }
        switch (status) {
            case "DIALING":
                return "通话中";
            case "CONNECTED":
                return "已接通";
            case "NO_ANSWER":
                return "未接通";
            case "BUSY":
                return "占线";
            case "INVALID":
                return "呼叫失败";
            default:
                return status;
        }
    }

    /**
     * 导出用号码规范化：去掉 +86 / 0086 国内前缀与分隔符。
     * 号码以 + 开头时 Excel 会把 "+86-138..." 当公式算成负数，导出前先洗成纯号码。
     */
    private String normalizeExportPhone(String phone) {
        if (!StringUtils.hasText(phone)) {
            return "";
        }
        String p = phone.trim().replace(" ", "").replace("-", "");
        if (p.startsWith("+86")) {
            p = p.substring(3);
        } else if (p.startsWith("0086")) {
            p = p.substring(4);
        }
        return p;
    }

    /**
     * 导出用的认领状态文案
     */
    private String claimStatusLabel(String claimStatus) {
        if (!StringUtils.hasText(claimStatus)) {
            return "";
        }
        switch (claimStatus) {
            case "NONE":
                return "未认领";
            case "CLAIMED":
                return "已认领";
            case "IGNORED":
                return "已忽略";
            default:
                return claimStatus;
        }
    }

    private String extractCompany(WhCallRecord record) {
        if (StringUtils.hasText(record.getTargetCompany())) {
            return record.getTargetCompany();
        }
        String text = record.getTranscriptText();
        if (StringUtils.hasText(text)) {
            String[] keywords = {"公司", "有限公司", "集团", "工厂", "商行", "事务所"};
            for (String kw : keywords) {
                int idx = text.indexOf(kw);
                if (idx > 0) {
                    int start = Math.max(0, idx - 12);
                    return text.substring(start, idx + kw.length()).replaceAll("[\n\r，,。.；;]", "").trim();
                }
            }
        }
        return "待认领（号码 " + record.getCalleePhone() + "）";
    }

    private String extractIdentity(WhCallRecord record) {
        String text = record.getTranscriptText();
        if (StringUtils.hasText(text)) {
            String[] keywords = {"我是", "这边是", "负责", "经理", "主管", "采购", "销售", "老板"};
            for (String kw : keywords) {
                int idx = text.indexOf(kw);
                if (idx >= 0) {
                    int end = Math.min(text.length(), idx + kw.length() + 12);
                    return text.substring(idx, end).replaceAll("[\n\r，,。.；;]", "").trim();
                }
            }
        }
        return "身份待确认";
    }

    private int configInt(String key, int defaultValue) {
        LambdaQueryWrapper<WhConfig> w = new LambdaQueryWrapper<>();
        w.eq(WhConfig::getConfigKey, key).last("limit 1");
        WhConfig config = whConfigMapper.selectOne(w);
        if (config == null || config.getConfigValue() == null || config.getConfigValue().isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(config.getConfigValue().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private Date plusMonths(Date date, int months) {
        java.util.Calendar calendar = java.util.Calendar.getInstance();
        calendar.setTime(date);
        calendar.add(java.util.Calendar.MONTH, months);
        return calendar.getTime();
    }

    private long daysLeft(Date expire) {
        if (expire == null) {
            return 0;
        }
        long diff = expire.getTime() - System.currentTimeMillis();
        return diff <= 0 ? 0 : diff / (24L * 60 * 60 * 1000);
    }

    private String formatDate(Date date) {
        return date == null ? "-" : new SimpleDateFormat("yyyy-MM-dd").format(date);
    }

    private Integer intOf(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        return Integer.parseInt(value.toString().trim());
    }

    private Long longOf(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        return Long.parseLong(value.toString().trim());
    }

    private SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
            return null;
        }
    }

    private void writeAudit(String bizType, Long bizId, String detail) {
        try {
            WhOperationAudit audit = new WhOperationAudit();
            audit.setBizType(bizType);
            audit.setBizId(bizId);
            SecurityUserInfo user = currentUser();
            if (user != null) {
                audit.setOperatorId(user.getUserId());
                audit.setOperatorName(user.getRealName());
            }
            audit.setActionDetail(detail);
            audit.setOperateTime(new Date());
            whOperationAuditMapper.insert(audit);
        } catch (Exception ignored) {
            // 审计失败不影响主流程
        }
    }
}
