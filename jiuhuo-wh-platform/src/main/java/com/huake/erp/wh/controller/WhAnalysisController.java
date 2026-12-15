package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.dao.mapper.WhAttentionListMapper;
import com.huake.erp.wh.dao.mapper.WhCallAnalysisMapper;
import com.huake.erp.wh.dao.mapper.WhCustomerProblemMapper;
import com.huake.erp.wh.dao.mapper.WhRequirementMapper;
import com.huake.erp.wh.entity.WhAttentionList;
import com.huake.erp.wh.entity.WhCallAnalysis;
import com.huake.erp.wh.entity.WhCustomerProblem;
import com.huake.erp.wh.entity.WhRequirement;
import com.huake.erp.wh.ai.WhAiClient;
import com.huake.erp.wh.service.WhAiAnalysisService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI分析与问题库 Controller
 * @author mcf
 */
@RestController
@RequestMapping("/wh/analysis")
@Api(tags = "外呼-AI分析与问题库")
public class WhAnalysisController {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Resource
    private WhCallAnalysisMapper whCallAnalysisMapper;
    @Resource
    private WhCustomerProblemMapper whCustomerProblemMapper;
    @Resource
    private WhAttentionListMapper whAttentionListMapper;
    @Resource
    private WhRequirementMapper whRequirementMapper;
    @Resource
    private WhAiAnalysisService whAiAnalysisService;
    @Resource
    private WhAiClient whAiClient;

    @PostMapping("/page")
    @ApiOperation("分析记录分页列表")
    public BaseResult<Page<WhCallAnalysis>> page(@RequestBody Map<String, Object> params) {
        int pageNum = params.get("pageNum") != null ? Integer.parseInt(params.get("pageNum").toString()) : 1;
        int pageSize = params.get("pageSize") != null ? Integer.parseInt(params.get("pageSize").toString()) : 10;
        Page<WhCallAnalysis> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<WhCallAnalysis> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallAnalysis::getDeleteFlag, 0);
        wrapper.orderByDesc(WhCallAnalysis::getCreateTime);
        return BaseResult.ofSuccess(whCallAnalysisMapper.selectPage(page, wrapper));
    }

    @GetMapping("/{id}")
    @ApiOperation("分析详情")
    public BaseResult<WhCallAnalysis> detail(@PathVariable Long id) {
        return BaseResult.ofSuccess(whCallAnalysisMapper.selectById(id));
    }

    @GetMapping("/byRecord/{recordId}")
    @ApiOperation("按通话记录查询最新 AI 分析（含五维评分、问题明细与入池状态）")
    public BaseResult<Map<String, Object>> byRecord(@PathVariable Long recordId) {
        Map<String, Object> data = new LinkedHashMap<>();
        LambdaQueryWrapper<WhCallAnalysis> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallAnalysis::getCallRecordId, recordId)
                .eq(WhCallAnalysis::getDeleteFlag, 0)
                .orderByDesc(WhCallAnalysis::getCreateTime)
                .last("limit 1");
        WhCallAnalysis analysis = whCallAnalysisMapper.selectOne(wrapper);
        if (analysis == null) {
            data.put("exists", false);
            data.put("problems", loadProblems(recordId));
            return BaseResult.ofSuccess(data);
        }
        Map<String, Object> score = toMap(analysis.getScoreJson());
        Map<String, Object> answer = toMap(analysis.getAnswerJson());
        int total = 0;
        for (Object value : score.values()) {
            total += toInt(value);
        }
        int fullScore = score.isEmpty() ? 0 : score.size() * 5;
        data.put("exists", true);
        data.put("id", analysis.getId());
        data.put("status", analysis.getStatus());
        data.put("lastError", analysis.getLastError());
        data.put("score", score);
        data.put("answer", answer);
        data.put("totalScore", total);
        data.put("totalScorePercent", fullScore == 0 ? 0 : total * 100 / fullScore);
        data.put("problems", loadProblems(recordId));
        return BaseResult.ofSuccess(data);
    }

    @PostMapping("/confirm")
    @ApiOperation("确认分析结果")
    public BaseResult<Integer> confirm(@RequestBody WhCallAnalysis analysis) {
        return BaseResult.ofSuccess(whCallAnalysisMapper.updateById(analysis));
    }

    @PostMapping("/generate/{recordId}")
    @ApiOperation("触发 AI 分析：调用大模型生成摘要、五维评分、问题与关注建议")
    public BaseResult<Map<String, Object>> generate(@PathVariable Long recordId) {
        return whAiAnalysisService.analyze(recordId);
    }

    @GetMapping("/ai-status")
    @ApiOperation("AI 分析配置状态（不返回密钥）")
    public BaseResult<Map<String, Object>> aiStatus() {
        Map<String, Object> status = new java.util.LinkedHashMap<>();
        status.put("available", whAiClient.available());
        status.put("model", whAiClient.model());
        String baseUrl = whAiClient.config("ai.baseUrl", "");
        status.put("baseUrl", baseUrl);
        status.put("timeoutMs", whAiClient.config("ai.timeoutMs", "30000"));
        return BaseResult.ofSuccess(status);
    }

    @PostMapping("/ai-test")
    @ApiOperation("AI 模型连通性测试：用表单或已保存配置发起一次最小对话")
    public BaseResult<Map<String, Object>> aiTest(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> params = body == null ? new LinkedHashMap<>() : body;
        Integer timeoutMs = null;
        Object timeout = params.get("timeoutMs");
        if (timeout != null) {
            try {
                timeoutMs = Integer.parseInt(String.valueOf(timeout).trim());
            } catch (NumberFormatException ignored) {
                timeoutMs = null;
            }
        }
        return BaseResult.ofSuccess(whAiClient.test(
                text(params.get("baseUrl")),
                text(params.get("apiKey")),
                text(params.get("model")),
                timeoutMs));
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    @PostMapping("/problem/page")
    @ApiOperation("问题库分页列表")
    public BaseResult<Page<WhCustomerProblem>> problemPage(@RequestBody Map<String, Object> params) {
        int pageNum = params.get("pageNum") != null ? Integer.parseInt(params.get("pageNum").toString()) : 1;
        int pageSize = params.get("pageSize") != null ? Integer.parseInt(params.get("pageSize").toString()) : 10;
        Page<WhCustomerProblem> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<WhCustomerProblem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCustomerProblem::getDeleteFlag, 0);
        if (hasText(params.get("priority"))) {
            wrapper.eq(WhCustomerProblem::getPriority, params.get("priority"));
        }
        if (hasText(params.get("confirmStatus"))) {
            wrapper.eq(WhCustomerProblem::getConfirmStatus, params.get("confirmStatus"));
        }
        if (hasText(params.get("category"))) {
            wrapper.eq(WhCustomerProblem::getCategory, params.get("category"));
        }
        if (hasText(params.get("keyword"))) {
            wrapper.like(WhCustomerProblem::getContent, params.get("keyword"));
        }
        wrapper.orderByDesc(WhCustomerProblem::getFirstAskTime);
        return BaseResult.ofSuccess(whCustomerProblemMapper.selectPage(page, wrapper));
    }

    /**
     * 前端下拉清空时会传空串，不能当成过滤条件，否则查询结果恒为空
     */
    private boolean hasText(Object value) {
        return value != null && StringUtils.hasText(value.toString());
    }

    @PostMapping("/problem/confirm")
    @ApiOperation("确认问题")
    public BaseResult<Integer> confirmProblem(@RequestBody WhCustomerProblem problem) {
        return BaseResult.ofSuccess(whCustomerProblemMapper.updateById(problem));
    }

    @PostMapping("/problem/confirmInPool")
    @ApiOperation("确认入池：问题转为研发需求池条目")
    public BaseResult<Map<String, Object>> confirmProblemInPool(@RequestBody Map<String, Object> body) {
        Long id = toLong(body.get("id"));
        if (id == null) {
            return BaseResult.ofFail(4610, "缺少问题 id");
        }
        WhCustomerProblem problem = whCustomerProblemMapper.selectById(id);
        if (problem == null) {
            return BaseResult.ofFail(4611, "问题不存在或已删除");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        if ("IN_POOL".equals(problem.getConfirmStatus())) {
            data.put("already", true);
            return BaseResult.ofSuccess(data);
        }
        problem.setConfirmStatus("IN_POOL");
        problem.setConfirmTime(new Date());
        problem.setConfirmUser(currentUserId());
        whCustomerProblemMapper.updateById(problem);

        WhRequirement requirement = new WhRequirement();
        requirement.setReqNo("REQ" + System.currentTimeMillis());
        requirement.setTitle(problem.getContent());
        requirement.setSourceType("通话分析");
        requirement.setPriority(mapPriority(problem.getPriority()));
        requirement.setProblemCount(1);
        requirement.setCustomerCount(1);
        requirement.setStatus("PENDING");
        requirement.setDeleteFlag(0);
        whRequirementMapper.insert(requirement);

        data.put("already", false);
        data.put("requirementId", requirement.getId());
        data.put("reqNo", requirement.getReqNo());
        return BaseResult.ofSuccess(data);
    }

    @PostMapping("/problem/ignore")
    @ApiOperation("忽略问题：不再跟进，也不进池")
    public BaseResult<Map<String, Object>> ignoreProblem(@RequestBody Map<String, Object> body) {
        Long id = toLong(body.get("id"));
        if (id == null) {
            return BaseResult.ofFail(4610, "缺少问题 id");
        }
        WhCustomerProblem problem = whCustomerProblemMapper.selectById(id);
        if (problem == null) {
            return BaseResult.ofFail(4611, "问题不存在或已删除");
        }
        problem.setConfirmStatus("IGNORED");
        problem.setConfirmTime(new Date());
        problem.setConfirmUser(currentUserId());
        whCustomerProblemMapper.updateById(problem);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        return BaseResult.ofSuccess(data);
    }

    @PostMapping("/attention/page")
    @ApiOperation("主管关注列表")
    public BaseResult<Page<WhAttentionList>> attentionPage(@RequestBody Map<String, Object> params) {
        int pageNum = params.get("pageNum") != null ? Integer.parseInt(params.get("pageNum").toString()) : 1;
        int pageSize = params.get("pageSize") != null ? Integer.parseInt(params.get("pageSize").toString()) : 10;
        Page<WhAttentionList> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<WhAttentionList> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(WhAttentionList::getCreateTime);
        return BaseResult.ofSuccess(whAttentionListMapper.selectPage(page, wrapper));
    }

    @PostMapping("/attention/conclusion/{id}")
    @ApiOperation("处理关注列表项")
    public BaseResult<Integer> attentionConclusion(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        WhAttentionList item = new WhAttentionList();
        item.setId(id);
        item.setStatus("PROCESSED");
        item.setConclusion((String) body.get("conclusion"));
        return BaseResult.ofSuccess(whAttentionListMapper.updateById(item));
    }

    // ==================== 内部工具 ====================

    private List<Map<String, Object>> loadProblems(Long recordId) {
        LambdaQueryWrapper<WhCustomerProblem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCustomerProblem::getCallRecordId, recordId)
                .eq(WhCustomerProblem::getDeleteFlag, 0)
                .orderByAsc(WhCustomerProblem::getFirstAskTime);
        List<WhCustomerProblem> list = whCustomerProblemMapper.selectList(wrapper);
        List<Map<String, Object>> result = new ArrayList<>();
        for (WhCustomerProblem item : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", item.getId());
            row.put("content", item.getContent());
            row.put("category", item.getCategory());
            row.put("intentLevel", item.getIntentLevel());
            row.put("priority", item.getPriority());
            row.put("confirmStatus", item.getConfirmStatus());
            row.put("firstAskTime", item.getFirstAskTime());
            result.add(row);
        }
        return result;
    }

    private Map<String, Object> toMap(String json) {
        if (!StringUtils.hasText(json)) {
            return new LinkedHashMap<>();
        }
        try {
            return OBJECT_MAPPER.readValue(json, new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private int toInt(Object value) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        if (value != null) {
            try {
                return Integer.parseInt(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** 问题优先级 HIGH/MEDIUM/LOW 映射到需求池的 P0/P1/P2 */
    private String mapPriority(String priority) {
        if ("HIGH".equals(priority)) {
            return "P0";
        }
        if ("LOW".equals(priority)) {
            return "P2";
        }
        return "P1";
    }

    private Long currentUserId() {
        try {
            return com.huake.erp.common.tools.util.SecurityUtil.getUser().getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
