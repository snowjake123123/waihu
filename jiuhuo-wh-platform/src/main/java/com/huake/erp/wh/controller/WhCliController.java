package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhDailySummaryMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhDailySummary;
import com.huake.erp.wh.entity.WhTranscript;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼 CLI / AI 分析通道
 * 对应需求 F10：CLI 接口输出转写文本与日小结，供 WorkBuddy/Codex/豆包/DeepSeek 读取，可增量拉取
 *
 * @author mcf
 * @since 2026-11-14
 */
@RestController
@RequestMapping("/wh/cli")
@Api(tags = "外呼-CLI分析通道")
public class WhCliController {

    private static final int DEFAULT_LIMIT = 100;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhTranscriptMapper whTranscriptMapper;

    @Resource
    private WhDailySummaryMapper whDailySummaryMapper;

    @GetMapping("/meta")
    @ApiOperation("CLI 通道元信息与增量游标说明")
    public BaseResult<Map<String, Object>> meta() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("channel", "wh-call-center-cli");
        result.put("description", "外呼系统只读分析通道，供 WorkBuddy / Codex / 豆包 / DeepSeek 等工具拉取通话转写与日小结，用于经营分析报告");
        result.put("cursorMode", "使用返回的 nextCursor（即最后一条记录的 updateTime）作为下次请求的 since 参数，实现增量拉取");
        result.put("endpoints", new String[]{"/wh/cli/calls", "/wh/cli/transcripts", "/wh/cli/daily-summaries"});
        result.put("auth", "沿用系统登录态 Bearer Token");
        result.put("readOnly", true);
        result.put("fields", new String[]{"callNo", "callerUserName", "calleeName", "calleePhone", "targetCompany",
                "targetType", "durationSec", "status", "summaryCode", "summaryText", "transcriptText"});
        return BaseResult.ofSuccess(result);
    }

    @GetMapping("/calls")
    @ApiOperation("增量拉取通话记录（含小结）")
    public BaseResult<Map<String, Object>> calls(@RequestParam(required = false) String since,
                                                  @RequestParam(required = false) String until,
                                                  @RequestParam(required = false) Integer limit) {
        int pageSize = limit == null || limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, 500);
        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallRecord::getDeleteFlag, 0);
        applyTimeRange(wrapper, since, until);
        wrapper.orderByAsc(WhCallRecord::getCallTime).last("limit " + pageSize);
        List<WhCallRecord> list = whCallRecordMapper.selectList(wrapper);

        List<Map<String, Object>> rows = new ArrayList<>(list.size());
        for (WhCallRecord r : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("callNo", r.getCallNo());
            row.put("callTime", formatDateTime(r.getCallTime()));
            row.put("callerUserName", r.getCallerUserName());
            row.put("calleeName", r.getCalleeName());
            row.put("calleePhone", r.getCalleePhone());
            row.put("targetCompany", r.getTargetCompany());
            row.put("targetType", r.getTargetType());
            row.put("targetId", r.getTargetId());
            row.put("durationSec", r.getDurationSec());
            row.put("status", r.getStatus());
            row.put("summaryCode", r.getSummaryCode());
            row.put("summaryText", r.getSummaryText());
            row.put("recognizedCompany", r.getRecognizedCompany());
            row.put("recognizedIdentity", r.getRecognizedIdentity());
            row.put("claimStatus", r.getClaimStatus());
            row.put("updateTime", formatDateTime(r.getUpdateTime()));
            rows.add(row);
        }
        return BaseResult.ofSuccess(wrapResult(rows, list.size() == pageSize ? lastUpdateTime(list) : null));
    }

    @GetMapping("/transcripts")
    @ApiOperation("增量拉取转写文本")
    public BaseResult<Map<String, Object>> transcripts(@RequestParam(required = false) String since,
                                                       @RequestParam(required = false) String until,
                                                       @RequestParam(required = false) Integer limit) {
        int pageSize = limit == null || limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, 500);
        LambdaQueryWrapper<WhTranscript> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhTranscript::getDeleteFlag, 0);
        if (since != null && !since.isEmpty()) {
            wrapper.ge(WhTranscript::getUpdateTime, parseDateTime(since));
        }
        if (until != null && !until.isEmpty()) {
            wrapper.le(WhTranscript::getUpdateTime, parseDateTime(until));
        }
        wrapper.orderByAsc(WhTranscript::getUpdateTime).last("limit " + pageSize);
        List<WhTranscript> list = whTranscriptMapper.selectList(wrapper);

        List<Map<String, Object>> rows = new ArrayList<>(list.size());
        for (WhTranscript t : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("callRecordId", t.getCallRecordId());
            row.put("status", t.getStatus());
            row.put("fullText", t.getFullText());
            row.put("speakerLabel", t.getSpeakerLabel());
            row.put("asrProvider", t.getAsrProvider());
            row.put("updateTime", formatDateTime(t.getUpdateTime()));
            rows.add(row);
        }
        String nextCursor = null;
        if (!list.isEmpty() && list.size() == pageSize) {
            nextCursor = formatDateTime(list.get(list.size() - 1).getUpdateTime());
        }
        return BaseResult.ofSuccess(wrapResult(rows, nextCursor));
    }

    @GetMapping("/daily-summaries")
    @ApiOperation("增量拉取日小结")
    public BaseResult<Map<String, Object>> dailySummaries(@RequestParam(required = false) String since,
                                                          @RequestParam(required = false) String until,
                                                          @RequestParam(required = false) Integer limit) {
        int pageSize = limit == null || limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, 500);
        LambdaQueryWrapper<WhDailySummary> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhDailySummary::getDeleteFlag, 0);
        if (since != null && !since.isEmpty()) {
            wrapper.ge(WhDailySummary::getSummaryDate, parseDateTime(since));
        }
        if (until != null && !until.isEmpty()) {
            wrapper.le(WhDailySummary::getSummaryDate, parseDateTime(until));
        }
        wrapper.orderByAsc(WhDailySummary::getSummaryDate).last("limit " + pageSize);
        List<WhDailySummary> list = whDailySummaryMapper.selectList(wrapper);

        List<Map<String, Object>> rows = new ArrayList<>(list.size());
        for (WhDailySummary s : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("summaryDate", formatDate(s.getSummaryDate()));
            row.put("callerUserName", s.getCallerUserName());
            row.put("callCount", s.getCallCount());
            row.put("connectedCount", s.getConnectedCount());
            row.put("durationTotal", s.getDurationTotal());
            row.put("feeTotal", s.getFeeTotal());
            row.put("summaryText", s.getSummaryText());
            row.put("status", s.getStatus());
            rows.add(row);
        }
        String nextCursor = null;
        if (!list.isEmpty() && list.size() == pageSize) {
            nextCursor = formatDate(list.get(list.size() - 1).getSummaryDate());
        }
        return BaseResult.ofSuccess(wrapResult(rows, nextCursor));
    }

    private void applyTimeRange(LambdaQueryWrapper<WhCallRecord> wrapper, String since, String until) {
        if (since != null && !since.isEmpty()) {
            wrapper.ge(WhCallRecord::getCallTime, parseDateTime(since));
        }
        if (until != null && !until.isEmpty()) {
            wrapper.le(WhCallRecord::getCallTime, parseDateTime(until));
        }
    }

    private Map<String, Object> wrapResult(List<Map<String, Object>> rows, String nextCursor) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", rows.size());
        result.put("nextCursor", nextCursor);
        result.put("generatedAt", formatDateTime(new Date()));
        result.put("data", rows);
        return result;
    }

    private String lastUpdateTime(List<WhCallRecord> list) {
        return list.isEmpty() ? null : formatDateTime(list.get(list.size() - 1).getUpdateTime());
    }

    private Date parseDateTime(String text) {
        try {
            if (text.length() >= 19) {
                return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(text.substring(0, 19));
            }
            if (text.length() >= 10) {
                return new SimpleDateFormat("yyyy-MM-dd").parse(text.substring(0, 10));
            }
            return new Date();
        } catch (Exception e) {
            return new Date();
        }
    }

    private String formatDateTime(Date date) {
        return date == null ? null : new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(date);
    }

    private String formatDate(Date date) {
        return date == null ? null : new SimpleDateFormat("yyyy-MM-dd").format(date);
    }
}
