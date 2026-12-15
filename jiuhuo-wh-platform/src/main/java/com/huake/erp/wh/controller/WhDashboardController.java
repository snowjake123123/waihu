package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskMapper;
import com.huake.erp.wh.dao.mapper.WhCustomerProblemMapper;
import com.huake.erp.wh.dao.mapper.WhFollowupLogMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhReplyTaskMapper;
import com.huake.erp.wh.dao.mapper.WhRequirementMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhCustomerProblem;
import com.huake.erp.wh.entity.WhFollowupLog;
import com.huake.erp.wh.entity.WhPhoneAuth;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 管理看板 Controller
 * @author mcf
 */
@RestController
@RequestMapping("/wh/dashboard")
@Api(tags = "外呼-管理看板")
public class WhDashboardController {

    @Resource
    private WhCallRecordMapper whCallRecordMapper;
    @Resource
    private WhCallTaskMapper whCallTaskMapper;
    @Resource
    private WhCustomerProblemMapper whCustomerProblemMapper;
    @Resource
    private WhReplyTaskMapper whReplyTaskMapper;
    @Resource
    private WhRequirementMapper whRequirementMapper;
    @Resource
    private WhPhoneAuthMapper whPhoneAuthMapper;
    @Resource
    private WhFollowupLogMapper whFollowupLogMapper;

    @GetMapping("/summary")
    @ApiOperation("看板汇总指标")
    public BaseResult<Map<String, Object>> summary() {
        Map<String, Object> result = new HashMap<>();

        // 外呼量
        long callCount = whCallRecordMapper.selectCount(null);
        result.put("callCount", callCount);

        // 任务数
        long taskCount = whCallTaskMapper.selectCount(null);
        result.put("taskCount", taskCount);

        // 问题数
        long problemCount = whCustomerProblemMapper.selectCount(null);
        result.put("problemCount", problemCount);

        // 回复任务数
        long replyCount = whReplyTaskMapper.selectCount(null);
        result.put("replyCount", replyCount);

        // 需求数
        long requirementCount = whRequirementMapper.selectCount(null);
        result.put("requirementCount", requirementCount);

        // 授权员工数（授权表跨租户维护，需显式限定当前登录租户）
        LambdaQueryWrapper<WhPhoneAuth> authWrapper = new LambdaQueryWrapper<>();
        authWrapper.eq(WhPhoneAuth::getDeleteFlag, 0);
        SecurityUserInfo currentUser = SecurityUtil.getUser();
        if (currentUser != null && currentUser.getTenantId() != null) {
            authWrapper.eq(WhPhoneAuth::getTenantId, currentUser.getTenantId());
        }
        long authCount = whPhoneAuthMapper.selectCount(authWrapper);
        result.put("authCount", authCount);

        return BaseResult.ofSuccess(result);
    }

    @GetMapping("/trend")
    @ApiOperation("近7天外呼量趋势")
    public BaseResult<List<Map<String, Object>>> trend() {
        List<Map<String, Object>> result = new ArrayList<>();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        Calendar start = Calendar.getInstance();
        start.add(Calendar.DAY_OF_MONTH, -6);
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);

        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(WhCallRecord::getCallTime, start.getTime());
        List<WhCallRecord> records = whCallRecordMapper.selectList(wrapper);

        Map<String, int[]> countMap = new LinkedHashMap<>();
        for (int i = 0; i < 7; i++) {
            Calendar c = (Calendar) start.clone();
            c.add(Calendar.DAY_OF_MONTH, i);
            countMap.put(sdf.format(c.getTime()), new int[]{0, 0});
        }
        for (WhCallRecord r : records) {
            if (r.getCallTime() == null) {
                continue;
            }
            String day = sdf.format(r.getCallTime());
            int[] cnt = countMap.get(day);
            if (cnt == null) {
                continue;
            }
            cnt[0]++;
            if ("CONNECTED".equals(r.getStatus())) {
                cnt[1]++;
            }
        }
        for (Map.Entry<String, int[]> entry : countMap.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", entry.getKey());
            item.put("callCount", entry.getValue()[0]);
            item.put("connectedCount", entry.getValue()[1]);
            result.add(item);
        }
        return BaseResult.ofSuccess(result);
    }

    /**
     * 日/周/月经营报告
     * <p>
     * 支持按 {@code date} 回溯历史：传入任意一天，DAY 取当天，WEEK 取该天所在自然周（周一 ~ 周日），
     * MONTH 取该天所在自然月；不传则取当前日 / 当前周 / 当前月。
     * 同时输出「按档案类型」与「按坐席」两个维度，以及每日趋势，前端据此渲染报表与图表。
     *
     * @param period DAY / WEEK / MONTH
     * @param date   yyyy-MM-dd，任意一天，用于回溯历史周期
     */
    @GetMapping("/periodReport")
    @ApiOperation("日/周/月经营报告（支持历史回溯，含按坐席维度）")
    public BaseResult<Map<String, Object>> periodReport(@RequestParam(defaultValue = "WEEK") String period,
                                                        @RequestParam(required = false) String date) {
        String periodType = normalizePeriod(period);
        Date[] range = resolvePeriodRange(periodType, date);
        Calendar start = Calendar.getInstance();
        start.setTime(range[0]);
        Calendar end = Calendar.getInstance();
        end.setTime(range[1]);

        SimpleDateFormat dayFormat = new SimpleDateFormat("yyyy-MM-dd");
        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallRecord::getDeleteFlag, 0)
                .ge(WhCallRecord::getCallTime, start.getTime())
                .le(WhCallRecord::getCallTime, end.getTime());
        List<WhCallRecord> records = whCallRecordMapper.selectList(wrapper);

        // 已写入跟进的通话集合（用于计算待跟进量）
        LambdaQueryWrapper<WhFollowupLog> fw = new LambdaQueryWrapper<>();
        fw.eq(WhFollowupLog::getDeleteFlag, 0);
        List<WhFollowupLog> followups = whFollowupLogMapper.selectList(fw);
        Set<Long> followedCallIds = new HashSet<>(followups.size());
        for (WhFollowupLog log : followups) {
            if (log.getCallRecordId() != null) {
                followedCallIds.add(log.getCallRecordId());
            }
        }

        // 区间内客户问题数（按创建时间），并按来源通话归集
        LambdaQueryWrapper<WhCustomerProblem> pw = new LambdaQueryWrapper<>();
        pw.ge(WhCustomerProblem::getCreateTime, start.getTime()).le(WhCustomerProblem::getCreateTime, end.getTime());
        List<WhCustomerProblem> problems = whCustomerProblemMapper.selectList(pw);
        Map<Long, Integer> problemCountByCall = new HashMap<>();
        for (WhCustomerProblem problem : problems) {
            if (problem.getCallRecordId() != null) {
                problemCountByCall.merge(problem.getCallRecordId(), 1, Integer::sum);
            }
        }

        Map<String, Stat> dimStats = new LinkedHashMap<>();
        for (String type : new String[]{"CUSTOMER", "SUPPLIER", "LOGISTICS", "OTHER"}) {
            dimStats.put(type, new Stat(type, dimensionName(type)));
        }
        Map<String, Stat> agentStats = new LinkedHashMap<>();

        Stat total = new Stat(null, null);
        Set<String> customerKeys = new LinkedHashSet<>();
        for (WhCallRecord record : records) {
            String type = record.getTargetType() == null ? "OTHER" : record.getTargetType();
            Stat dim = dimStats.get(type);
            if (dim == null) {
                dim = dimStats.get("OTHER");
            }
            String agentKey = record.getCallerUserId() == null
                    ? (StringUtils.hasText(record.getCallerUserName()) ? "NAME:" + record.getCallerUserName() : "UNKNOWN")
                    : "ID:" + record.getCallerUserId();
            String agentName = StringUtils.hasText(record.getCallerUserName()) ? record.getCallerUserName() : "未识别坐席";
            Stat agent = agentStats.get(agentKey);
            if (agent == null) {
                agent = new Stat(agentKey, agentName);
                agentStats.put(agentKey, agent);
            }
            int problemCount = record.getId() == null ? 0 : problemCountByCall.getOrDefault(record.getId(), 0);
            boolean followed = record.getId() != null && followedCallIds.contains(record.getId());
            dim.accept(record, problemCount, followed);
            agent.accept(record, problemCount, followed);
            total.accept(record, problemCount, followed);
            if (record.getTargetId() != null) {
                customerKeys.add(record.getTargetType() + ":" + record.getTargetId());
            } else if (StringUtils.hasText(record.getTargetCompany())) {
                customerKeys.add("NAME:" + record.getTargetCompany().trim());
            }
        }

        List<Map<String, Object>> dimensions = new ArrayList<>(dimStats.size());
        for (Stat stat : dimStats.values()) {
            Map<String, Object> dim = stat.toMap();
            dim.put("targetType", stat.key);
            dim.put("dimensionName", stat.name);
            dimensions.add(dim);
        }

        List<Map<String, Object>> agents = new ArrayList<>(agentStats.size());
        for (Stat stat : agentStats.values()) {
            Map<String, Object> agent = stat.toMap();
            agent.put("agentKey", stat.key);
            agent.put("agentName", stat.name);
            agent.put("lastCallTime", stat.lastCallTime);
            agents.add(agent);
        }
        agents.sort(Comparator.comparingInt((Map<String, Object> a) -> ((Integer) a.get("callCount"))).reversed());

        // 按日趋势
        List<Map<String, Object>> dailyTrend = new ArrayList<>();
        Calendar cursor = (Calendar) start.clone();
        while (!cursor.after(end)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", dayFormat.format(cursor.getTime()));
            item.put("callCount", 0);
            item.put("connectedCount", 0);
            item.put("durationTotal", 0);
            dailyTrend.add(item);
            cursor.add(Calendar.DAY_OF_MONTH, 1);
        }
        Map<String, Map<String, Object>> dayMap = new HashMap<>(dailyTrend.size());
        for (Map<String, Object> item : dailyTrend) {
            dayMap.put((String) item.get("date"), item);
        }
        for (WhCallRecord record : records) {
            if (record.getCallTime() == null) {
                continue;
            }
            Map<String, Object> item = dayMap.get(dayFormat.format(record.getCallTime()));
            if (item == null) {
                continue;
            }
            item.put("callCount", ((Integer) item.get("callCount")) + 1);
            item.put("durationTotal", ((Integer) item.get("durationTotal"))
                    + (record.getDurationSec() == null ? 0 : record.getDurationSec()));
            if ("CONNECTED".equals(record.getStatus())) {
                item.put("connectedCount", ((Integer) item.get("connectedCount")) + 1);
            }
        }

        Map<String, Object> totalMap = total.toMap();
        totalMap.put("problemCount", problems.size());
        totalMap.put("activeDays", total.days.size());
        totalMap.put("activeAgents", agentStats.size());
        totalMap.put("customerCount", customerKeys.size());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("period", periodType);
        result.put("startDate", dayFormat.format(start.getTime()));
        result.put("endDate", dayFormat.format(end.getTime()));
        result.put("total", totalMap);
        result.put("dimensions", dimensions);
        result.put("agents", agents);
        result.put("dailyTrend", dailyTrend);
        result.put("reportTitle", dayFormat.format(start.getTime()) + " ~ " + dayFormat.format(end.getTime())
                + periodLabel(periodType) + "外呼经营报告");
        return BaseResult.ofSuccess(result);
    }

    /**
     * 归一化周期参数：只认 DAY / WEEK / MONTH，其余回落 WEEK
     */
    private String normalizePeriod(String period) {
        if ("DAY".equalsIgnoreCase(period)) {
            return "DAY";
        }
        if ("MONTH".equalsIgnoreCase(period)) {
            return "MONTH";
        }
        return "WEEK";
    }

    private String periodLabel(String periodType) {
        if ("DAY".equals(periodType)) {
            return " 日度";
        }
        if ("MONTH".equals(periodType)) {
            return " 月度";
        }
        return " 周度";
    }

    /**
     * 解析日/周/月区间：date 为区间内任意一天，未传则取当前日 / 当前周 / 当前月
     *
     * @return [start, end]
     */
    private Date[] resolvePeriodRange(String periodType, String date) {
        Calendar start = Calendar.getInstance();
        Calendar end = Calendar.getInstance();
        if (StringUtils.hasText(date)) {
            try {
                start.setTime(new SimpleDateFormat("yyyy-MM-dd").parse(date.trim()));
            } catch (ParseException ignored) {
                // 日期格式不合法时回落当前时间
            }
        }
        if ("DAY".equals(periodType)) {
            start.set(Calendar.HOUR_OF_DAY, 0);
            start.set(Calendar.MINUTE, 0);
            start.set(Calendar.SECOND, 0);
            start.set(Calendar.MILLISECOND, 0);
            end.setTime(start.getTime());
        } else if ("MONTH".equals(periodType)) {
            start.set(Calendar.DAY_OF_MONTH, 1);
            start.set(Calendar.HOUR_OF_DAY, 0);
            start.set(Calendar.MINUTE, 0);
            start.set(Calendar.SECOND, 0);
            start.set(Calendar.MILLISECOND, 0);
            end.setTime(start.getTime());
            end.add(Calendar.MONTH, 1);
            end.add(Calendar.DAY_OF_MONTH, -1);
        } else {
            // 以周一为一周起点
            int dow = start.get(Calendar.DAY_OF_WEEK);
            int offset = (dow + 5) % 7;
            start.add(Calendar.DAY_OF_MONTH, -offset);
            start.set(Calendar.HOUR_OF_DAY, 0);
            start.set(Calendar.MINUTE, 0);
            start.set(Calendar.SECOND, 0);
            start.set(Calendar.MILLISECOND, 0);
            end.setTime(start.getTime());
            end.add(Calendar.DAY_OF_MONTH, 6);
        }
        end.set(Calendar.HOUR_OF_DAY, 23);
        end.set(Calendar.MINUTE, 59);
        end.set(Calendar.SECOND, 59);
        end.set(Calendar.MILLISECOND, 999);
        return new Date[]{start.getTime(), end.getTime()};
    }

    private String dimensionName(String type) {
        if ("CUSTOMER".equals(type)) {
            return "客户";
        }
        if ("SUPPLIER".equals(type)) {
            return "供应商";
        }
        if ("LOGISTICS".equals(type)) {
            return "物流服务商";
        }
        return "其他（未建档/公共外呼）";
    }

    @GetMapping("/problem-category")
    @ApiOperation("客户问题分类统计（可限定周/月区间）")
    public BaseResult<List<Map<String, Object>>> problemCategory(@RequestParam(required = false) String period,
                                                                 @RequestParam(required = false) String date) {
        QueryWrapper<WhCustomerProblem> wrapper = new QueryWrapper<>();
        wrapper.select("category", "COUNT(*) AS cnt").isNotNull("category");
        if (StringUtils.hasText(period)) {
            Date[] range = resolvePeriodRange(normalizePeriod(period), date);
            wrapper.ge("create_time", range[0]).le("create_time", range[1]);
        }
        wrapper.groupBy("category");
        List<Map<String, Object>> rows = whCustomerProblemMapper.selectMaps(wrapper);

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("category", row.get("category") == null ? "未分类" : row.get("category"));
            item.put("count", row.get("cnt"));
            result.add(item);
        }
        return BaseResult.ofSuccess(result);
    }

    /**
     * 统计累加器：同一套口径同时用于总量、档案类型维度与坐席维度
     */
    private static final class Stat {
        private final String key;
        private final String name;
        private int callCount;
        private int connectedCount;
        private int durationTotal;
        private int summaryCount;
        private int pendingFollowup;
        private int problemCount;
        private BigDecimal feeTotal = BigDecimal.ZERO;
        private final Set<String> days = new LinkedHashSet<>();
        private final Set<String> targets = new LinkedHashSet<>();
        private Date lastCallTime;

        private Stat(String key, String name) {
            this.key = key;
            this.name = name;
        }

        private void accept(WhCallRecord record, int callProblems, boolean followed) {
            callCount++;
            int duration = record.getDurationSec() == null ? 0 : record.getDurationSec();
            durationTotal += duration;
            feeTotal = feeTotal.add(record.getFee() == null ? BigDecimal.ZERO : record.getFee());
            problemCount += callProblems;
            if ("CONNECTED".equals(record.getStatus())) {
                connectedCount++;
            }
            boolean hasSummary = record.getSummaryCode() != null && !record.getSummaryCode().isEmpty();
            if (hasSummary) {
                summaryCount++;
                if (!followed) {
                    pendingFollowup++;
                }
            }
            if (record.getCallTime() != null) {
                days.add(new SimpleDateFormat("yyyy-MM-dd").format(record.getCallTime()));
                if (lastCallTime == null || record.getCallTime().after(lastCallTime)) {
                    lastCallTime = record.getCallTime();
                }
            }
            if (record.getTargetId() != null) {
                targets.add(record.getTargetType() + ":" + record.getTargetId());
            } else if (StringUtils.hasText(record.getTargetCompany())) {
                targets.add("NAME:" + record.getTargetCompany().trim());
            }
        }

        private Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("callCount", callCount);
            map.put("connectedCount", connectedCount);
            map.put("unconnectedCount", callCount - connectedCount);
            map.put("connectRate", callCount == 0 ? "0.00"
                    : String.format("%.2f", connectedCount * 100.0 / callCount));
            map.put("durationTotal", durationTotal);
            map.put("avgDuration", connectedCount == 0 ? 0 : durationTotal / connectedCount);
            map.put("feeTotal", feeTotal);
            map.put("summaryCount", summaryCount);
            map.put("pendingFollowup", pendingFollowup);
            map.put("problemCount", problemCount);
            map.put("customerCount", targets.size());
            map.put("activeDays", days.size());
            return map;
        }
    }
}
