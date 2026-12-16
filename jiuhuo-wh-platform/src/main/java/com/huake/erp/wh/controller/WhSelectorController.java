package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhSelectorMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhPhoneAuth;
import com.huake.erp.wh.support.WhErpSelectorClient;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 外呼模块下拉数据源 Controller
 * <p>
 * 把外呼各页面里「手填姓名 / ID」的输入项改为下拉选择时统一使用。
 *
 * @author mcf
 * @since 2026-11-18
 */
@RestController
@RequestMapping("/wh/selector")
@Api(tags = "外呼-下拉数据源")
public class WhSelectorController {

    @Resource
    private WhSelectorMapper whSelectorMapper;

    @Resource
    private WhErpSelectorClient whErpSelectorClient;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhPhoneAuthMapper whPhoneAuthMapper;

    private static final Set<String> ID_KEYS = new HashSet<>(Arrays.asList(
            "id", "userid", "deptid", "orgid", "parentid"));

    /**
     * 员工列表（含所属部门、手机号），供授权、任务坐席选择
     *
     * @param tenantId 指定租户时只返回该租户员工，留空取当前登录租户
     * @param orgId    指定组织时只返回该组织员工，0 或留空不限
     */
    @GetMapping("/users")
    @ApiOperation("员工下拉数据")
    public BaseResult<List<Map<String, Object>>> users(@RequestParam(required = false) String keyword,
                                                       @RequestParam(required = false) String tenantId,
                                                       @RequestParam(required = false) String orgId) {
        // 未指定租户时回落当前登录租户，避免把全平台员工暴露给普通坐席
        String tid = resolveTenantId(tenantId);
        if (whErpSelectorClient.enabled()) {
            Map<String, String> params = param(keyword, null);
            params.put("tenantId", tid);
            params.put("orgId", orgId);
            return BaseResult.ofSuccess(whErpSelectorClient.fetch("/wh/selector/users", params));
        }
        List<Map<String, Object>> raw = whSelectorMapper.selectUsers(keyword, tid, orgId);
        // 一个用户可能挂在多个部门下，按 userId 去重，部门取第一条
        Map<Object, Map<String, Object>> merged = new LinkedHashMap<>();
        for (Map<String, Object> row : raw) {
            Object userId = getIgnoreCase(row, "userId");
            if (userId == null) {
                continue;
            }
            Map<String, Object> exist = merged.get(userId);
            if (exist == null) {
                merged.put(userId, row);
            } else if (isBlank(getIgnoreCase(exist, "deptName")) && !isBlank(getIgnoreCase(row, "deptName"))) {
                exist.put("deptId", getIgnoreCase(row, "deptId"));
                exist.put("deptName", getIgnoreCase(row, "deptName"));
            }
        }
        List<Map<String, Object>> result = new ArrayList<>(merged.values());
        normalizeIds(result);
        return BaseResult.ofSuccess(result);
    }

    /**
     * 已授权坐席下拉（只含启用中的授权）
     * <p>
     * 外呼任务的「归属坐席」必须落在已授权坐席内：这里直接读本租户启用中的授权记录，
     * 而不是全量员工，避免任务被指派给没有外呼权限的人。
     * 同一员工可能存在多条授权（不同组织），按 userId 去重，保留组织信息最完整的一条。
     *
     * @param keyword 姓名 / 外显号码 模糊搜索
     */
    @GetMapping("/seats")
    @ApiOperation("已授权坐席下拉数据")
    public BaseResult<List<Map<String, Object>>> seats(@RequestParam(required = false) String keyword) {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null || user.getTenantId() == null) {
            return BaseResult.ofSuccess(new ArrayList<>());
        }
        LambdaQueryWrapper<WhPhoneAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPhoneAuth::getDeleteFlag, 0)
                .eq(WhPhoneAuth::getAuthStatus, 1)
                .eq(WhPhoneAuth::getTenantId, user.getTenantId());
        if (StringUtils.hasText(keyword)) {
            final String kw = keyword.trim();
            wrapper.and(w -> w.like(WhPhoneAuth::getUserName, kw)
                    .or().like(WhPhoneAuth::getDisplayPhone, kw)
                    .or().like(WhPhoneAuth::getDeptName, kw));
        }
        wrapper.orderByAsc(WhPhoneAuth::getUserName);
        List<WhPhoneAuth> auths = whPhoneAuthMapper.selectList(wrapper);

        Map<Object, Map<String, Object>> merged = new LinkedHashMap<>();
        for (WhPhoneAuth auth : auths) {
            if (auth.getUserId() == null) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>(8);
            row.put("userId", String.valueOf(auth.getUserId()));
            row.put("userName", auth.getUserName());
            row.put("deptId", auth.getDeptId() == null ? null : String.valueOf(auth.getDeptId()));
            row.put("deptName", auth.getDeptName());
            row.put("orgId", auth.getOrgId() == null ? null : String.valueOf(auth.getOrgId()));
            row.put("orgName", auth.getOrgName());
            row.put("phone", auth.getDisplayPhone());
            Map<String, Object> exist = merged.get(auth.getUserId());
            if (exist == null) {
                merged.put(auth.getUserId(), row);
            } else if (isBlank(exist.get("deptName")) && !isBlank(auth.getDeptName())) {
                exist.put("deptId", row.get("deptId"));
                exist.put("deptName", row.get("deptName"));
            }
        }
        return BaseResult.ofSuccess(new ArrayList<>(merged.values()));
    }

    /**
     * 部门列表
     *
     * @param tenantId 指定租户
     * @param orgId    指定组织
     */
    @GetMapping("/depts")
    @ApiOperation("部门下拉数据")
    public BaseResult<List<Map<String, Object>>> depts(@RequestParam(required = false) String keyword,
                                                       @RequestParam(required = false) String tenantId,
                                                       @RequestParam(required = false) String orgId) {
        String tid = resolveTenantId(tenantId);
        if (whErpSelectorClient.enabled()) {
            Map<String, String> params = param(keyword, null);
            params.put("tenantId", tid);
            params.put("orgId", orgId);
            return BaseResult.ofSuccess(whErpSelectorClient.fetch("/wh/selector/depts", params));
        }
        List<Map<String, Object>> list = whSelectorMapper.selectDepts(keyword, tid, orgId);
        normalizeIds(list);
        return BaseResult.ofSuccess(list);
    }

    /**
     * 档案下拉数据（按档案归属类型）
     *
     * @param type CUSTOMER / SUPPLIER / LOGISTICS（历史 CARRIER 兼容）
     */
    @GetMapping("/archives")
    @ApiOperation("档案下拉数据")
    public BaseResult<List<Map<String, Object>>> archives(@RequestParam(required = false) String type,
                                                          @RequestParam(required = false) String keyword) {
        String t = type == null ? "CUSTOMER" : type.trim().toUpperCase();
        if (whErpSelectorClient.enabled()) {
            return BaseResult.ofSuccess(whErpSelectorClient.fetch("/wh/selector/archives", param(keyword, t)));
        }
        List<Map<String, Object>> list;
        switch (t) {
            case "SUPPLIER":
                list = whSelectorMapper.selectSuppliers(keyword);
                break;
            case "LOGISTICS":
            // 历史前端/任务里把承运商写成 CARRIER，同一类档案不能落回客户
            case "CARRIER":
                list = whSelectorMapper.selectLogistics(keyword);
                break;
            case "CUSTOMER":
            default:
                list = whSelectorMapper.selectCustomers(keyword);
                break;
        }
        normalizeIds(list);
        normalizePhones(list);
        return BaseResult.ofSuccess(list);
    }

    /**
     * 档案联系人列表（一个档案下的多个联系人及电话）
     * <p>
     * 工作台「选择联系人」用：先按档案类型选档案，再取该档案的联系人，
     * 选中的联系人直接回填被叫号码与联系人姓名。
     *
     * @param type      CUSTOMER / SUPPLIER（物流服务商没有联系人子表）
     * @param archiveId 档案 ID
     */
    @GetMapping("/contacts")
    @ApiOperation("档案联系人列表")
    public BaseResult<List<Map<String, Object>>> contacts(@RequestParam(required = false) String type,
                                                          @RequestParam(required = false) String archiveId,
                                                          @RequestParam(required = false) String keyword) {
        if (!StringUtils.hasText(archiveId)) {
            return BaseResult.ofSuccess(new ArrayList<>());
        }
        if (whErpSelectorClient.enabled()) {
            Map<String, String> params = new HashMap<>(4);
            params.put("archiveType", type == null ? "CUSTOMER" : type);
            params.put("archiveId", archiveId.trim());
            if (StringUtils.hasText(keyword)) {
                params.put("keyword", keyword.trim());
            }
            return BaseResult.ofSuccess(whErpSelectorClient.fetch("/wh/selector/contacts", params));
        }
        return BaseResult.ofSuccess(new ArrayList<>());
    }

    /**
     * 按号码反查档案，并带出最近外呼记录
     * <p>
     * 工作台快捷拨号用：输入手机号后自动匹配 ERP 客户/供货商/承运商档案，
     * 同时返回本租户最近 3 通该号码的外呼，方便坐席判断是否老客户、上次沟通结果。
     *
     * @param phone 被叫号码
     */
    @GetMapping("/archive-by-phone")
    @ApiOperation("按号码反查档案（含最近外呼）")
    public BaseResult<Map<String, Object>> archiveByPhone(@RequestParam(required = false) String phone) {
        Map<String, Object> result = new LinkedHashMap<>();
        String digits = phone == null ? "" : phone.replaceAll("[^0-9]", "");
        result.put("phone", digits);
        result.put("candidates", new ArrayList<>());
        result.put("recentCalls", new ArrayList<>());
        if (digits.length() < 7) {
            return BaseResult.ofSuccess(result);
        }
        // 档案主数据归 ERP，启用远程取数时转发，未启用则只返回最近外呼
        if (whErpSelectorClient.enabled()) {
            Map<String, String> params = new HashMap<>(2);
            params.put("phone", digits);
            result.put("candidates", whErpSelectorClient.fetch("/wh/selector/archive-by-phone", params));
        }
        String suffix = digits.length() > 8 ? digits.substring(digits.length() - 8) : digits;
        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallRecord::getDeleteFlag, 0)
                .like(WhCallRecord::getCalleePhone, suffix)
                .orderByDesc(WhCallRecord::getCallTime)
                .last("LIMIT 3");
        List<WhCallRecord> records = whCallRecordMapper.selectList(wrapper);
        List<Map<String, Object>> recentCalls = new ArrayList<>(records.size());
        for (WhCallRecord record : records) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("callId", record.getId() == null ? null : String.valueOf(record.getId()));
            item.put("callTime", record.getCallTime());
            item.put("status", record.getStatus());
            item.put("durationSec", record.getDurationSec());
            item.put("callerUserName", record.getCallerUserName());
            item.put("targetCompany", record.getTargetCompany());
            item.put("calleeName", record.getCalleeName());
            recentCalls.add(item);
        }
        result.put("recentCalls", recentCalls);
        return BaseResult.ofSuccess(result);
    }

    /**
     * 组装转发给 ERP 的查询参数
     */
    private static Map<String, String> param(String keyword, String type) {
        Map<String, String> params = new HashMap<>(4);
        if (keyword != null && !keyword.trim().isEmpty()) {
            params.put("keyword", keyword.trim());
        }
        if (type != null && !type.trim().isEmpty()) {
            params.put("type", type.trim());
        }
        return params;
    }

    /**
     * 租户解析：显式指定优先，否则回落当前登录租户
     * <p>
     * 员工/部门下拉在授权页需要跨租户，但工作台的其它选择器不带租户参数，
     * 这里统一兜底，避免未指定时把全平台人员暴露出去。
     */
    private static String resolveTenantId(String tenantId) {
        if (StringUtils.hasText(tenantId)) {
            return tenantId.trim();
        }
        SecurityUserInfo user = SecurityUtil.getUser();
        return user == null || user.getTenantId() == null ? null : String.valueOf(user.getTenantId());
    }

    /**
     * 雪花 ID 转字符串，避免前端 JS Number 精度丢失
     */
    private static void normalizeIds(List<Map<String, Object>> list) {
        if (list == null) {
            return;
        }
        for (Map<String, Object> row : list) {
            for (Map.Entry<String, Object> entry : row.entrySet()) {
                String key = entry.getKey();
                if (key != null && ID_KEYS.contains(key.toLowerCase()) && entry.getValue() instanceof Number) {
                    entry.setValue(String.valueOf(entry.getValue()));
                }
            }
        }
    }

    /**
     * 联系人电话清洗为可直接拨打的手机号：去掉 +86 前缀、空格与连字符
     */
    private static void normalizePhones(List<Map<String, Object>> list) {
        if (list == null) {
            return;
        }
        for (Map<String, Object> row : list) {
            for (Map.Entry<String, Object> entry : row.entrySet()) {
                if (entry.getKey() == null || !"contactphone".equalsIgnoreCase(entry.getKey())) {
                    continue;
                }
                Object value = entry.getValue();
                if (value == null) {
                    continue;
                }
                String digits = String.valueOf(value).replaceAll("[^0-9]", "");
                if (digits.isEmpty()) {
                    entry.setValue(null);
                    continue;
                }
                if (digits.length() > 11 && digits.startsWith("86")) {
                    digits = digits.substring(2);
                }
                if (digits.length() > 11 && digits.startsWith("0")) {
                    digits = digits.replaceFirst("^0+", "");
                }
                entry.setValue(digits);
            }
        }
    }

    private static Object getIgnoreCase(Map<String, Object> map, String key) {
        if (map == null) {
            return null;
        }
        Object direct = map.get(key);
        if (direct != null) {
            return direct;
        }
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return null;
    }

    private static boolean isBlank(Object v) {
        return v == null || String.valueOf(v).trim().isEmpty();
    }
}
