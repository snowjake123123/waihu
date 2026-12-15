package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhDailySummaryMapper;
import com.huake.erp.wh.dao.mapper.WhFollowupLogMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhDailySummary;
import com.huake.erp.wh.entity.WhFollowupLog;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼日小结 Controller
 * 对应需求 F5：通话结束自动生成小结，以天为单位聚合，可编辑确认并写入跟进记录
 *
 * @author mcf
 * @since 2026-11-14
 */
@RestController
@RequestMapping("/wh/summary")
@Api(tags = "外呼-日小结与跟进")
public class WhSummaryController {

    private static final String STATUS_CONNECTED = "CONNECTED";

    @Resource
    private WhDailySummaryMapper whDailySummaryMapper;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhFollowupLogMapper whFollowupLogMapper;

    @PostMapping("/daily/generate")
    @ApiOperation("生成指定日期的日小结（按主叫人聚合）")
    public BaseResult<List<WhDailySummary>> generate(@RequestBody(required = false) Map<String, Object> body) {
        Date date = parseDate(body != null && body.get("date") != null ? body.get("date").toString() : null);
        List<WhDailySummary> result = generateFor(date);
        return BaseResult.ofSuccess(result);
    }

    @PostMapping("/daily/page")
    @ApiOperation("日小结分页列表")
    public BaseResult<Page<WhDailySummary>> page(@RequestBody Map<String, Object> body) {
        int pageNum = body.get("pageNum") == null ? 1 : Integer.parseInt(body.get("pageNum").toString());
        int pageSize = body.get("pageSize") == null ? 10 : Integer.parseInt(body.get("pageSize").toString());
        Page<WhDailySummary> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<WhDailySummary> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhDailySummary::getDeleteFlag, 0);
        if (body.get("callerUserName") != null && !body.get("callerUserName").toString().isEmpty()) {
            wrapper.like(WhDailySummary::getCallerUserName, body.get("callerUserName"));
        }
        if (body.get("startDate") != null && !body.get("startDate").toString().isEmpty()) {
            wrapper.ge(WhDailySummary::getSummaryDate, parseDate(body.get("startDate").toString()));
        }
        if (body.get("endDate") != null && !body.get("endDate").toString().isEmpty()) {
            wrapper.le(WhDailySummary::getSummaryDate, parseDate(body.get("endDate").toString()));
        }
        if (body.get("status") != null && !body.get("status").toString().isEmpty()) {
            wrapper.eq(WhDailySummary::getStatus, body.get("status"));
        }
        wrapper.orderByDesc(WhDailySummary::getSummaryDate);
        return BaseResult.ofSuccess(whDailySummaryMapper.selectPage(page, wrapper));
    }

    @GetMapping("/daily/{id}")
    @ApiOperation("日小结详情")
    public BaseResult<WhDailySummary> detail(@PathVariable Long id) {
        return BaseResult.ofSuccess(whDailySummaryMapper.selectById(id));
    }

    @PostMapping("/daily/{id}/save")
    @ApiOperation("编辑保存日小结内容")
    public BaseResult<WhDailySummary> save(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        WhDailySummary summary = whDailySummaryMapper.selectById(id);
        if (summary == null) {
            return BaseResult.ofFail(4600, "日小结不存在");
        }
        if (body.get("summaryText") != null) {
            summary.setSummaryText(body.get("summaryText").toString());
        }
        if (body.get("status") != null) {
            summary.setStatus(body.get("status").toString());
        }
        whDailySummaryMapper.updateById(summary);
        return BaseResult.ofSuccess(summary);
    }

    @PostMapping("/daily/{id}/writeFollowUp")
    @ApiOperation("日小结写入档案跟进记录")
    public BaseResult<Map<String, Object>> writeFollowUp(@PathVariable Long id) {
        WhDailySummary summary = whDailySummaryMapper.selectById(id);
        if (summary == null) {
            return BaseResult.ofFail(4600, "日小结不存在");
        }
        WhFollowupLog log = new WhFollowupLog();
        log.setSummaryCode("DS-" + new SimpleDateFormat("yyyyMMdd").format(summary.getSummaryDate() == null ? new Date() : summary.getSummaryDate()));
        log.setFollowupContent(summary.getSummaryText());
        log.setFollowupType("PHONE");
        log.setTargetType("DAILY");
        log.setStatus("SUCCESS");
        SecurityUserInfo user = currentUser();
        if (user != null) {
            log.setOperatorId(user.getUserId());
            log.setOperatorName(user.getRealName());
        }
        whFollowupLogMapper.insert(log);

        summary.setStatus("WRITTEN");
        whDailySummaryMapper.updateById(summary);

        Map<String, Object> result = new HashMap<>(4);
        result.put("followupLogId", log.getId());
        result.put("status", summary.getStatus());
        return BaseResult.ofSuccess(result);
    }

    private List<WhDailySummary> generateFor(Date date) {
        Calendar c = Calendar.getInstance();
        c.setTime(date);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        Date dayStart = c.getTime();
        c.add(Calendar.DAY_OF_MONTH, 1);
        Date dayEnd = c.getTime();

        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallRecord::getDeleteFlag, 0)
                .ge(WhCallRecord::getCallTime, dayStart)
                .lt(WhCallRecord::getCallTime, dayEnd);
        List<WhCallRecord> calls = whCallRecordMapper.selectList(wrapper);

        // 按主叫人聚合
        Map<Long, List<WhCallRecord>> grouped = new LinkedHashMap<>();
        for (WhCallRecord call : calls) {
            Long key = call.getCallerUserId() == null ? -1L : call.getCallerUserId();
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(call);
        }

        List<WhDailySummary> result = new ArrayList<>();
        for (Map.Entry<Long, List<WhCallRecord>> entry : grouped.entrySet()) {
            List<WhCallRecord> list = entry.getValue();
            String callerName = list.get(0).getCallerUserName();

            int connected = 0;
            int durationTotal = 0;
            BigDecimal feeTotal = BigDecimal.ZERO;
            StringBuilder detail = new StringBuilder();
            for (WhCallRecord call : list) {
                if (STATUS_CONNECTED.equals(call.getStatus())) {
                    connected++;
                }
                durationTotal += call.getDurationSec() == null ? 0 : call.getDurationSec();
                feeTotal = feeTotal.add(call.getFee() == null ? BigDecimal.ZERO : call.getFee());
                detail.append("- ").append(call.getCalleeName() == null ? call.getCalleePhone() : call.getCalleeName())
                        .append("（").append(call.getTargetCompany() == null ? "未建档" : call.getTargetCompany()).append("）：")
                        .append(call.getSummaryText() == null ? "无小结" : call.getSummaryText().replace("\n", " "))
                        .append("\n");
            }

            WhDailySummary summary = new WhDailySummary();
            summary.setSummaryDate(dayStart);
            summary.setCallerUserId(entry.getKey());
            summary.setCallerUserName(callerName);
            summary.setCallCount(list.size());
            summary.setConnectedCount(connected);
            summary.setDurationTotal(durationTotal);
            summary.setFeeTotal(feeTotal);
            summary.setStatus("DRAFT");
            summary.setSummaryText("【" + new SimpleDateFormat("yyyy-MM-dd").format(dayStart) + " 日小结 - " + (callerName == null ? "未知坐席" : callerName) + "】\n"
                    + "通话总数：" + list.size() + " 通，接通 " + connected + " 通，总时长 " + durationTotal + " 秒，话费合计 " + feeTotal + " 元\n"
                    + "当日明细：\n" + detail);

            // 同一日期+主叫人唯一，已存在则更新
            LambdaQueryWrapper<WhDailySummary> existWrapper = new LambdaQueryWrapper<>();
            existWrapper.eq(WhDailySummary::getSummaryDate, dayStart)
                    .eq(WhDailySummary::getCallerUserId, entry.getKey())
                    .eq(WhDailySummary::getDeleteFlag, 0)
                    .last("limit 1");
            WhDailySummary exist = whDailySummaryMapper.selectOne(existWrapper);
            if (exist != null) {
                summary.setId(exist.getId());
                whDailySummaryMapper.updateById(summary);
            } else {
                whDailySummaryMapper.insert(summary);
            }
            result.add(summary);
        }
        return result;
    }

    private Date parseDate(String text) {
        if (text == null || text.isEmpty()) {
            return new Date();
        }
        try {
            if (text.length() >= 10) {
                return new SimpleDateFormat("yyyy-MM-dd").parse(text.substring(0, 10));
            }
            return new SimpleDateFormat("yyyy-MM-dd").parse(text);
        } catch (Exception e) {
            return new Date();
        }
    }

    private SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
            return null;
        }
    }
}
