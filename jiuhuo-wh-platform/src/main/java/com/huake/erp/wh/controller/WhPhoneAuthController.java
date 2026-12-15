package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhPhoneAuth;
import com.huake.erp.wh.service.WhPhoneAuthService;
import com.huake.erp.wh.vo.req.WhPhoneAuthPageReqVo;
import com.huake.erp.wh.vo.req.WhPhoneAuthSaveReqVo;
import com.huake.erp.wh.vo.resp.WhPhoneAuthPageRespVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼电话授权 Controller
 *
 * @author mcf
 * @since 2026-11-13
 */
@RestController
@RequestMapping("/wh/auth")
@Api(tags = "外呼-电话授权管理")
public class WhPhoneAuthController {

    @Resource
    private WhPhoneAuthService whPhoneAuthService;

    @Resource
    private WhPhoneAuthMapper whPhoneAuthMapper;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    /**
     * 本月起点
     */
    private Date monthStart() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime();
    }

    /**
     * 本月通话明细（用于按人/按部门统计真实外呼量与话费）
     * <p>
     * 管理端跨租户查看授权时需统计指定租户，通话记录表仍保留默认租户隔离，
     * 这里临时放开拦截并显式按 tenantId 过滤，既保证跨租户准确，也不会串到其他租户。
     */
    private List<WhCallRecord> monthRecords(Long tenantId) {
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        try {
            TenantIgnoreContext.setIgnore(true);
            LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhCallRecord::getDeleteFlag, 0)
                    .ge(WhCallRecord::getCallTime, monthStart());
            if (tenantId != null && tenantId > 0) {
                wrapper.eq(WhCallRecord::getTenantId, tenantId);
            }
            return whCallRecordMapper.selectList(wrapper);
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }
    }

    /**
     * 解析租户：请求显式指定优先，否则取当前登录租户
     */
    private Long resolveTenantId(Long requested) {
        if (requested != null && requested > 0) {
            return requested;
        }
        SecurityUserInfo user = SecurityUtil.getUser();
        return user == null ? null : user.getTenantId();
    }

    @GetMapping("/current")
    @ApiOperation("当前登录人的外呼授权信息（外显号码/启用状态/录音提示音）")
    public BaseResult<Map<String, Object>> current() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("displayPhone", null);
        result.put("authStatus", 0);
        result.put("promptText", null);
        result.put("canCall", false);
        result.put("authTime", null);
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null) {
            return BaseResult.ofSuccess(result);
        }
        LambdaQueryWrapper<WhPhoneAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPhoneAuth::getUserId, user.getUserId())
                .eq(WhPhoneAuth::getDeleteFlag, 0)
                .orderByDesc(WhPhoneAuth::getAuthTime)
                .last("limit 1");
        List<WhPhoneAuth> list = whPhoneAuthMapper.selectList(wrapper);
        if (list == null || list.isEmpty()) {
            return BaseResult.ofSuccess(result);
        }
        WhPhoneAuth auth = list.get(0);
        int status = auth.getAuthStatus() == null ? 0 : auth.getAuthStatus();
        result.put("displayPhone", auth.getDisplayPhone());
        result.put("authStatus", status);
        result.put("authTime", auth.getAuthTime());
        result.put("canCall", status == 1);
        result.put("promptText", "本通话将被录音，用于服务质量与事实核对");
        return BaseResult.ofSuccess(result);
    }

    @GetMapping("/statistics")
    @ApiOperation("电话授权统计卡：已授权员工数/本月外呼次数/本月话费合计")
    public BaseResult<Map<String, Object>> statistics(@RequestParam(required = false) Long tenantId,
                                                      @RequestParam(required = false) Long orgId) {
        Long tid = resolveTenantId(tenantId);
        LambdaQueryWrapper<WhPhoneAuth> all = new LambdaQueryWrapper<>();
        all.eq(WhPhoneAuth::getDeleteFlag, 0);
        if (tid != null && tid > 0) {
            all.eq(WhPhoneAuth::getTenantId, tid);
        }
        if (orgId != null && orgId > 0) {
            all.eq(WhPhoneAuth::getOrgId, orgId);
        }
        List<WhPhoneAuth> list = whPhoneAuthMapper.selectList(all);

        int authorizedCount = 0;
        int totalCount = list.size();
        for (WhPhoneAuth auth : list) {
            if (auth.getAuthStatus() != null && auth.getAuthStatus() == 1) {
                authorizedCount++;
            }
        }

        // 外呼次数与话费以通话记录实际数据为准（需求 F2：可按人/部门统计）
        List<WhCallRecord> records = monthRecords(tid);
        int monthCallCount = records.size();
        BigDecimal monthFee = BigDecimal.ZERO;
        for (WhCallRecord record : records) {
            if (record.getFee() != null) {
                monthFee = monthFee.add(record.getFee());
            }
        }

        Map<String, Object> result = new HashMap<>(8);
        result.put("authorizedCount", authorizedCount);
        result.put("disabledCount", totalCount - authorizedCount);
        result.put("totalCount", totalCount);
        result.put("monthCallCount", monthCallCount);
        result.put("monthFee", monthFee);
        return BaseResult.ofSuccess(result);
    }

    @GetMapping("/statistics/byUser")
    @ApiOperation("按人统计外呼次数、接通次数、通话时长与话费（需求 F2）")
    public BaseResult<List<Map<String, Object>>> statisticsByUser(@RequestParam(required = false) Long tenantId) {
        Long tid = resolveTenantId(tenantId);
        LambdaQueryWrapper<WhPhoneAuth> aw = new LambdaQueryWrapper<>();
        aw.eq(WhPhoneAuth::getDeleteFlag, 0);
        if (tid != null && tid > 0) {
            aw.eq(WhPhoneAuth::getTenantId, tid);
        }
        List<WhPhoneAuth> auths = whPhoneAuthMapper.selectList(aw);
        Map<Long, WhPhoneAuth> authMap = new HashMap<>(auths.size());
        for (WhPhoneAuth auth : auths) {
            if (auth.getUserId() != null) {
                authMap.put(auth.getUserId(), auth);
            }
        }

        Map<Long, Map<String, Object>> userMap = new LinkedHashMap<>();
        for (WhCallRecord record : monthRecords(tid)) {
            Long key = record.getCallerUserId() == null ? -1L : record.getCallerUserId();
            Map<String, Object> item = userMap.computeIfAbsent(key, k -> {
                Map<String, Object> m = new HashMap<>(10);
                WhPhoneAuth auth = authMap.get(k);
                m.put("callerUserId", k);
                m.put("callerUserName", auth != null ? auth.getUserName() : null);
                m.put("callerPhone", auth != null ? auth.getDisplayPhone() : null);
                m.put("deptName", auth != null ? auth.getDeptName() : null);
                m.put("authStatus", auth != null ? auth.getAuthStatus() : null);
                m.put("callCount", 0);
                m.put("connectedCount", 0);
                m.put("durationTotal", 0);
                m.put("fee", BigDecimal.ZERO);
                return m;
            });
            item.put("callCount", ((Number) item.get("callCount")).intValue() + 1);
            if ("CONNECTED".equals(record.getStatus())) {
                item.put("connectedCount", ((Number) item.get("connectedCount")).intValue() + 1);
            }
            int duration = record.getDurationSec() == null ? 0 : record.getDurationSec();
            item.put("durationTotal", ((Number) item.get("durationTotal")).intValue() + duration);
            BigDecimal fee = record.getFee() == null ? BigDecimal.ZERO : record.getFee();
            item.put("fee", ((BigDecimal) item.get("fee")).add(fee));
        }
        return BaseResult.ofSuccess(new ArrayList<>(userMap.values()));
    }

    @GetMapping("/statistics/byDept")
    @ApiOperation("按部门统计授权人数、外呼次数与话费")
    public BaseResult<List<Map<String, Object>>> statisticsByDept(@RequestParam(required = false) Long tenantId) {
        Long tid = resolveTenantId(tenantId);
        LambdaQueryWrapper<WhPhoneAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPhoneAuth::getDeleteFlag, 0);
        if (tid != null && tid > 0) {
            wrapper.eq(WhPhoneAuth::getTenantId, tid);
        }
        List<WhPhoneAuth> list = whPhoneAuthMapper.selectList(wrapper);

        Map<String, Map<String, Object>> deptMap = new LinkedHashMap<>();
        for (WhPhoneAuth auth : list) {
            String deptName = auth.getDeptName() == null ? "未分配部门" : auth.getDeptName();
            Map<String, Object> item = deptMap.computeIfAbsent(deptName, k -> {
                Map<String, Object> m = new HashMap<>(8);
                m.put("deptName", k);
                m.put("authCount", 0);
                m.put("callCount", 0);
                m.put("fee", BigDecimal.ZERO);
                return m;
            });
            int authCount = (int) item.get("authCount");
            if (auth.getAuthStatus() != null && auth.getAuthStatus() == 1) {
                item.put("authCount", authCount + 1);
            }
        }

        // 通话次数与话费按主叫人所属部门聚合
        Map<Long, String> userDept = new HashMap<>(list.size());
        for (WhPhoneAuth auth : list) {
            if (auth.getUserId() != null) {
                userDept.put(auth.getUserId(), auth.getDeptName() == null ? "未分配部门" : auth.getDeptName());
            }
        }
        for (WhCallRecord record : monthRecords(tid)) {
            String deptName = record.getCallerUserId() == null ? null : userDept.get(record.getCallerUserId());
            if (deptName == null) {
                deptName = "未分配部门";
            }
            Map<String, Object> item = deptMap.computeIfAbsent(deptName, k -> {
                Map<String, Object> m = new HashMap<>(8);
                m.put("deptName", k);
                m.put("authCount", 0);
                m.put("callCount", 0);
                m.put("fee", BigDecimal.ZERO);
                return m;
            });
            item.put("callCount", ((Number) item.get("callCount")).intValue() + 1);
            BigDecimal fee = record.getFee() == null ? BigDecimal.ZERO : record.getFee();
            item.put("fee", ((BigDecimal) item.get("fee")).add(fee));
        }
        return BaseResult.ofSuccess(new ArrayList<>(deptMap.values()));
    }

    @GetMapping("/quota")
    @ApiOperation("坐席配额使用情况：上限 / 已授权 / 剩余（已授权数为实时统计）")
    public BaseResult<Map<String, Object>> quota(@RequestParam(required = false) Long tenantId,
                                                @RequestParam(required = false) Long orgId,
                                                @RequestParam(required = false) Long appId) {
        return BaseResult.ofSuccess(whPhoneAuthService.quota(tenantId, orgId, appId));
    }

    @GetMapping("/app-quotas")
    @ApiOperation("按应用汇总坐席配额与占用（企业端坐席页顶部展示）")
    public BaseResult<List<Map<String, Object>>> appQuotas(@RequestParam(required = false) Long tenantId) {
        return BaseResult.ofSuccess(whPhoneAuthService.appQuotas(tenantId));
    }

    @PostMapping("/page")
    @ApiOperation("电话授权分页列表")
    public BaseResult<Page<WhPhoneAuthPageRespVo>> page(@RequestBody WhPhoneAuthPageReqVo reqVo) {
        return whPhoneAuthService.page(reqVo);
    }

    @PostMapping("/save")
    @ApiOperation("保存电话授权（新增/编辑）")
    public BaseResult<Integer> save(@Valid @RequestBody WhPhoneAuthSaveReqVo reqVo) {
        return whPhoneAuthService.save(reqVo);
    }

    @PostMapping("/toggleStatus")
    @ApiOperation("修改授权状态（启用/停用）")
    public BaseResult<Integer> toggleStatus(@RequestParam Long id, @RequestParam Integer status) {
        return whPhoneAuthService.toggleStatus(id, status);
    }

    @PostMapping("/delete")
    @ApiOperation("删除电话授权")
    public BaseResult<Integer> delete(@RequestParam Long id) {
        return whPhoneAuthService.delete(id);
    }
}
