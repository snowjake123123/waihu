package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.ai.WhAiClient;
import com.huake.erp.wh.dao.mapper.WhAttentionListMapper;
import com.huake.erp.wh.dao.mapper.WhCallAnalysisMapper;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhCustomerProblemMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhAttentionList;
import com.huake.erp.wh.entity.WhCallAnalysis;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhCustomerProblem;
import com.huake.erp.wh.entity.WhTranscript;
import com.huake.erp.wh.service.WhAiAnalysisService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼通话 AI 分析实现：调用 OpenAI 兼容大模型，解析结构化结果并落库。
 *
 * @author mcf
 * @since 2026-11-18
 */
@Service
public class WhAiAnalysisServiceImpl implements WhAiAnalysisService {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhAiAnalysisServiceImpl.class);

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /** 转写文本送入模型的长度上限，避免超长文本拖慢调用 */
    private static final int TRANSCRIPT_LIMIT = 3000;

    private static final String SYSTEM_PROMPT =
            "你是 ERP 外呼通话质检分析助手。只输出一个 JSON 对象，不要输出任何解释文字，不要使用 markdown 代码块。";

    private static final String[] SCORE_DIMENSIONS =
            {"沟通态度", "需求把握", "专业度", "推进效果", "信息完整"};

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhTranscriptMapper whTranscriptMapper;

    @Resource
    private WhCallAnalysisMapper whCallAnalysisMapper;

    @Resource
    private WhCustomerProblemMapper whCustomerProblemMapper;

    @Resource
    private WhAttentionListMapper whAttentionListMapper;

    @Resource
    private WhAiClient whAiClient;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> analyze(Long recordId) {
        WhCallRecord record = whCallRecordMapper.selectById(recordId);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        if (!whAiClient.available()) {
            return BaseResult.ofFail(4700,
                    "AI 分析未启用或未配置，请先在「外呼配置」填写 AI 的 BaseUrl、API Key 与模型名");
        }
        try {
            Map<String, Object> result = doAnalyze(record);
            return BaseResult.ofSuccess(result);
        } catch (Exception e) {
            LOGGER.error("AI 分析失败，recordId={}", recordId, e);
            markFailed(recordId, e.getMessage());
            return BaseResult.ofFail(4701, "AI 分析失败：" + e.getMessage());
        }
    }

    @Override
    public String tryAiSummary(Long recordId) {
        if (!whAiClient.available()) {
            return null;
        }
        WhCallRecord record = whCallRecordMapper.selectById(recordId);
        if (record == null) {
            return null;
        }
        try {
            Map<String, Object> result = doAnalyze(record);
            Object summary = result.get("summary");
            return summary == null ? null : String.valueOf(summary);
        } catch (Exception e) {
            LOGGER.warn("AI 小结生成失败，回退规则模板，recordId={}，原因：{}", recordId, e.getMessage());
            markFailed(recordId, e.getMessage());
            return null;
        }
    }

    private Map<String, Object> doAnalyze(WhCallRecord record) throws Exception {
        String transcript = resolveTranscript(record);
        String prompt = buildPrompt(record, transcript);
        String content = whAiClient.chat(SYSTEM_PROMPT, prompt);
        Map<String, Object> parsed = parseJson(content);

        String summary = text(parsed.get("summary"), "通话已完成，模型未给出摘要");
        Map<String, Integer> score = parseScore(parsed.get("score"));
        int totalScore = intValue(parsed.get("totalScore"), sumScore(score));
        List<Map<String, Object>> problems = parseProblems(parsed.get("problems"));
        boolean attention = boolValue(parsed.get("attention"));
        String attentionReason = text(parsed.get("attentionReason"), "");
        List<String> followups = parseFollowups(parsed.get("followups"));

        saveAnalysis(record, summary, score, totalScore, problems, attention, attentionReason, followups);
        saveProblems(record, problems);
        saveAttention(record, score, totalScore, attention, attentionReason);

        record.setSummaryText(summary);
        if (!StringUtils.hasText(record.getSummaryCode())) {
            record.setSummaryCode(buildSummaryCode(record));
        }
        whCallRecordMapper.updateById(record);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recordId", record.getId());
        result.put("summary", summary);
        result.put("summaryCode", record.getSummaryCode());
        result.put("score", score);
        result.put("totalScore", totalScore);
        result.put("problems", problems);
        result.put("attention", attention);
        result.put("attentionReason", attentionReason);
        result.put("followups", followups);
        result.put("model", whAiClient.model());
        return result;
    }

    private String resolveTranscript(WhCallRecord record) {
        LambdaQueryWrapper<WhTranscript> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhTranscript::getCallRecordId, record.getId())
                .orderByDesc(WhTranscript::getId)
                .last("limit 1");
        WhTranscript transcript = whTranscriptMapper.selectOne(wrapper);
        if (transcript != null && StringUtils.hasText(transcript.getFullText())) {
            return transcript.getFullText();
        }
        return StringUtils.hasText(record.getTranscriptText()) ? record.getTranscriptText() : "";
    }

    private String buildPrompt(WhCallRecord record, String transcript) {
        StringBuilder sb = new StringBuilder();
        sb.append("请分析下面这通外呼电话，输出 JSON。\n\n通话信息：\n");
        sb.append("- 通话对象：").append(displayName(record)).append("\n");
        sb.append("- 被叫号码：").append(nvl(record.getCalleePhone())).append("\n");
        sb.append("- 档案归属：").append(targetTypeText(record.getTargetType())).append("\n");
        sb.append("- 坐席：").append(nvl(record.getCallerUserName())).append("\n");
        sb.append("- 通话时长：").append(record.getDurationSec() == null ? 0 : record.getDurationSec())
                .append(" 秒\n");
        sb.append("- 通话状态：").append(nvl(record.getStatus())).append("\n");
        sb.append("- 备注：").append(nvl(record.getRemark())).append("\n\n");
        sb.append("转写文本：\n");
        if (StringUtils.hasText(transcript)) {
            sb.append(transcript.length() > TRANSCRIPT_LIMIT
                    ? transcript.substring(0, TRANSCRIPT_LIMIT) + "……（后略）"
                    : transcript).append("\n\n");
        } else {
            sb.append("（本次没有转写文本，请仅依据上面的通话元数据做保守分析，并在摘要中说明信息有限）\n\n");
        }
        sb.append("返回 JSON 字段要求：\n");
        sb.append("1. summary：120 字以内中文摘要，写清客户诉求、沟通结论；\n");
        sb.append("2. score：对象，五个维度各 1-5 分的整数，键固定为 ")
                .append(String.join("、", SCORE_DIMENSIONS)).append("；\n");
        sb.append("3. totalScore：五项之和（整数）；\n");
        sb.append("4. problems：数组，最多 5 条，每条形如 "
                + "{\"content\":\"一句话描述客户问题\",\"category\":\"价格/质量/交期/售后/合作/其他\","
                + "\"intentLevel\":\"HIGH/MEDIUM/LOW\",\"priority\":\"HIGH/MEDIUM/LOW\"}；无明确问题返回空数组；\n");
        sb.append("5. attention：布尔值，是否需要主管关注（如客户强烈不满、明确流失、投诉）；\n");
        sb.append("6. attentionReason：需要关注时写原因，否则空字符串；\n");
        sb.append("7. followups：字符串数组，1-3 条后续动作建议。\n");
        return sb.toString();
    }

    private void saveAnalysis(WhCallRecord record, String summary, Map<String, Integer> score, int totalScore,
                              List<Map<String, Object>> problems, boolean attention, String attentionReason,
                              List<String> followups) throws Exception {
        LambdaQueryWrapper<WhCallAnalysis> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallAnalysis::getCallRecordId, record.getId()).last("limit 1");
        WhCallAnalysis analysis = whCallAnalysisMapper.selectOne(wrapper);
        if (analysis == null) {
            analysis = new WhCallAnalysis();
            analysis.setCallRecordId(record.getId());
            analysis.setDeleteFlag(0);
        }
        analysis.setStatus("DONE");
        analysis.setScoreJson(OBJECT_MAPPER.writeValueAsString(score));
        analysis.setProblemsJson(OBJECT_MAPPER.writeValueAsString(problems));
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("summary", summary);
        answer.put("totalScore", totalScore);
        answer.put("attention", attention);
        answer.put("attentionReason", attentionReason);
        answer.put("followups", followups);
        answer.put("model", whAiClient.model());
        analysis.setAnswerJson(OBJECT_MAPPER.writeValueAsString(answer));
        analysis.setAiDraftMark(1);
        analysis.setRetryCount(0);
        analysis.setLastError(null);
        if (analysis.getId() == null) {
            whCallAnalysisMapper.insert(analysis);
        } else {
            whCallAnalysisMapper.updateById(analysis);
        }
    }

    private void saveProblems(WhCallRecord record, List<Map<String, Object>> problems) {
        LambdaQueryWrapper<WhCustomerProblem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCustomerProblem::getCallRecordId, record.getId())
                .eq(WhCustomerProblem::getConfirmStatus, "PENDING");
        whCustomerProblemMapper.delete(wrapper);
        if (problems.isEmpty()) {
            return;
        }
        Date now = new Date();
        for (Map<String, Object> item : problems) {
            WhCustomerProblem problem = new WhCustomerProblem();
            problem.setCallRecordId(record.getId());
            problem.setCustomerId(record.getTargetId());
            problem.setContent(text(item.get("content"), "未命名问题"));
            problem.setCategory(text(item.get("category"), "其他"));
            problem.setIntentLevel(text(item.get("intentLevel"), "MEDIUM"));
            problem.setPriority(text(item.get("priority"), "MEDIUM"));
            problem.setFirstAskTime(now);
            problem.setConfirmStatus("PENDING");
            problem.setModified(0);
            problem.setDeleteFlag(0);
            whCustomerProblemMapper.insert(problem);
        }
    }

    private void saveAttention(WhCallRecord record, Map<String, Integer> score, int totalScore,
                               boolean attention, String attentionReason) throws Exception {
        int threshold = intValue(whAiClient.config("ai.low.score.threshold", "60"), 60);
        int fullScore = SCORE_DIMENSIONS.length * 5;
        int percent = fullScore == 0 ? 0 : totalScore * 100 / fullScore;
        boolean needAttention = attention || percent < threshold;
        LambdaQueryWrapper<WhAttentionList> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhAttentionList::getCallRecordId, record.getId()).last("limit 1");
        WhAttentionList entity = whAttentionListMapper.selectOne(wrapper);
        if (!needAttention) {
            if (entity != null) {
                entity.setStatus("CLOSED");
                entity.setConclusion("AI 复评后分数正常，自动关闭");
                whAttentionListMapper.updateById(entity);
            }
            return;
        }
        String conclusion = StringUtils.hasText(attentionReason)
                ? attentionReason : "AI 评分 " + percent + " 分（百分制）低于阈值 " + threshold + "，建议主管关注";
        if (entity == null) {
            entity = new WhAttentionList();
            entity.setCallRecordId(record.getId());
            entity.setCreateTime(new Date());
            entity.setDeleteFlag(0);
            entity.setTenantId(currentTenantId());
            entity.setStatus("PENDING");
            entity.setTotalScore(totalScore);
            entity.setScoreJson(OBJECT_MAPPER.writeValueAsString(score));
            entity.setConclusion(truncate(conclusion, 500));
            whAttentionListMapper.insert(entity);
        } else {
            entity.setStatus("PENDING");
            entity.setTotalScore(totalScore);
            entity.setScoreJson(OBJECT_MAPPER.writeValueAsString(score));
            entity.setConclusion(truncate(conclusion, 500));
            whAttentionListMapper.updateById(entity);
        }
    }

    private void markFailed(Long recordId, String error) {
        try {
            LambdaQueryWrapper<WhCallAnalysis> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhCallAnalysis::getCallRecordId, recordId).last("limit 1");
            WhCallAnalysis analysis = whCallAnalysisMapper.selectOne(wrapper);
            if (analysis == null) {
                analysis = new WhCallAnalysis();
                analysis.setCallRecordId(recordId);
                analysis.setDeleteFlag(0);
                analysis.setRetryCount(0);
                analysis.setAiDraftMark(1);
            }
            analysis.setStatus("FAILED");
            analysis.setLastError(truncate(error == null ? "未知错误" : error, 500));
            analysis.setRetryCount(analysis.getRetryCount() == null ? 1 : analysis.getRetryCount() + 1);
            if (analysis.getId() == null) {
                whCallAnalysisMapper.insert(analysis);
            } else {
                whCallAnalysisMapper.updateById(analysis);
            }
        } catch (Exception e) {
            LOGGER.warn("记录 AI 分析失败状态时出错，recordId={}，{}", recordId, e.getMessage());
        }
    }

    private Map<String, Object> parseJson(String content) throws Exception {
        String value = content == null ? "" : content.trim();
        int start = value.indexOf('{');
        int end = value.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalStateException("模型未返回 JSON：" + truncate(value, 200));
        }
        value = value.substring(start, end + 1);
        return OBJECT_MAPPER.readValue(value, new TypeReference<Map<String, Object>>() {
        });
    }

    private Map<String, Integer> parseScore(Object raw) {
        Map<String, Integer> score = new LinkedHashMap<>();
        if (raw instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) raw;
            for (String dimension : SCORE_DIMENSIONS) {
                int value = intValue(map.get(dimension), 3);
                score.put(dimension, Math.max(1, Math.min(5, value)));
            }
        }
        if (score.isEmpty()) {
            for (String dimension : SCORE_DIMENSIONS) {
                score.put(dimension, 3);
            }
        }
        return score;
    }

    private List<Map<String, Object>> parseProblems(Object raw) {
        List<Map<String, Object>> problems = new ArrayList<>();
        if (!(raw instanceof List)) {
            return problems;
        }
        for (Object item : (List<?>) raw) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<?, ?> map = (Map<?, ?>) item;
            String content = text(map.get("content"), "");
            if (!StringUtils.hasText(content)) {
                continue;
            }
            Map<String, Object> problem = new LinkedHashMap<>();
            problem.put("content", truncate(content, 500));
            problem.put("category", text(map.get("category"), "其他"));
            problem.put("intentLevel", text(map.get("intentLevel"), "MEDIUM"));
            problem.put("priority", text(map.get("priority"), "MEDIUM"));
            problems.add(problem);
            if (problems.size() >= 5) {
                break;
            }
        }
        return problems;
    }

    private List<String> parseFollowups(Object raw) {
        List<String> followups = new ArrayList<>();
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                String value = text(item, "");
                if (StringUtils.hasText(value)) {
                    followups.add(value);
                }
                if (followups.size() >= 3) {
                    break;
                }
            }
        }
        return followups;
    }

    private int sumScore(Map<String, Integer> score) {
        int total = 0;
        for (Integer value : score.values()) {
            total += value == null ? 0 : value;
        }
        return total;
    }

    private int intValue(Object raw, int defaultValue) {
        if (raw instanceof Number) {
            return ((Number) raw).intValue();
        }
        if (raw != null) {
            try {
                return Integer.parseInt(String.valueOf(raw).trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private boolean boolValue(Object raw) {
        if (raw instanceof Boolean) {
            return (Boolean) raw;
        }
        return raw != null && "true".equalsIgnoreCase(String.valueOf(raw));
    }

    private String text(Object raw, String defaultValue) {
        if (raw == null) {
            return defaultValue;
        }
        String value = String.valueOf(raw).trim();
        return value.isEmpty() ? defaultValue : value;
    }

    private String displayName(WhCallRecord record) {
        if (StringUtils.hasText(record.getTargetCompany())) {
            return record.getTargetCompany();
        }
        if (StringUtils.hasText(record.getCalleeName())) {
            return record.getCalleeName();
        }
        return nvl(record.getCalleePhone());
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

    private String buildSummaryCode(WhCallRecord record) {
        Date base = record.getCallTime() == null ? new Date() : record.getCallTime();
        String idSuffix = record.getId() == null ? "0000" : String.valueOf(record.getId());
        idSuffix = idSuffix.length() > 4 ? idSuffix.substring(idSuffix.length() - 4) : idSuffix;
        return "SM-" + new SimpleDateFormat("yyyyMMdd").format(base) + "-" + idSuffix;
    }

    private Long currentTenantId() {
        try {
            return com.huake.erp.common.tools.util.SecurityUtil.getUser().getTenantId();
        } catch (Exception e) {
            return null;
        }
    }

    private String nvl(String value) {
        return value == null ? "" : value;
    }

    private String truncate(String value, int length) {
        if (value == null) {
            return null;
        }
        return value.length() > length ? value.substring(0, length) : value;
    }
}
