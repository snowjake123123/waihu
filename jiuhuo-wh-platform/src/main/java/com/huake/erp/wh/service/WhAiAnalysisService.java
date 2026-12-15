package com.huake.erp.wh.service;

import com.huake.erp.model.base.response.BaseResult;

import java.util.Map;

/**
 * 外呼通话 AI 分析服务。
 *
 * @author mcf
 * @since 2026-11-18
 */
public interface WhAiAnalysisService {

    /**
     * 对指定通话记录执行 AI 分析：调用大模型生成摘要、五维评分、客户问题与关注建议，
     * 并写入 wh_call_analysis、wh_customer_problem、wh_attention_list。
     *
     * @param recordId 通话记录ID
     * @return 分析结果
     */
    BaseResult<Map<String, Object>> analyze(Long recordId);

    /**
     * 尝试用大模型生成跟进小结文本，失败或未配置时返回 null，由调用方回退到规则模板。
     *
     * @param recordId 通话记录ID
     * @return 摘要文本或 null
     */
    String tryAiSummary(Long recordId);
}
