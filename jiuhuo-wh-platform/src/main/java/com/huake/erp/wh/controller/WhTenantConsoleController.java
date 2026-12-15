package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhBillingInvoiceMapper;
import com.huake.erp.wh.dao.mapper.WhBillingUsageMapper;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAppMapper;
import com.huake.erp.wh.entity.WhBillingInvoice;
import com.huake.erp.wh.entity.WhBillingUsage;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhPhoneAuth;
import com.huake.erp.wh.entity.WhPlatformAccount;
import com.huake.erp.wh.entity.WhPlatformApp;
import com.huake.erp.wh.platform.WhPlatformFactory;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhPhoneAuthService;
import com.huake.erp.wh.vo.req.WhPhoneAuthPageReqVo;
import com.huake.erp.wh.vo.req.WhPhoneAuthSaveReqVo;
import com.huake.erp.wh.vo.resp.WhPhoneAuthPageRespVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼平台-企业控制台（租户管理端）
 * <p>
 * 面向购买系统的客户管理员：只能看到和使用本租户的数据。
 * 所有接口都不接受前端传入的租户，租户一律取自登录态，从接口层锁死数据域，
 * 避免出现「客户在自己后台看到别家租户的坐席和账单」。
 *
 * @author mcf
 * @since 2026-11-24
 */
@RestController
@RequestMapping("/wh/tenant")
@Api(tags = "外呼平台-企业控制台")
public class WhTenantConsoleController {

    @Resource
    private WhPhoneAuthService whPhoneAuthService;

    @Resource
    private WhPhoneAuthMapper whPhoneAuthMapper;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhPlatformAppMapper whPlatformAppMapper;

    @Resource
    private WhBillingUsageMapper whBillingUsageMapper;

    @Resource
    private WhBillingInvoiceMapper whBillingInvoiceMapper;

    @Resource
    private WhPlatformFactory whPlatformFactory;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    /**
     * 企业概览：坐席使用、本月通话、本月话费、账单待付
     */
    @GetMapping("/overview")
    @ApiOperation("企业概览")
    public BaseResult<Map<String, Object>> overview() {
        Long tenantId = currentTenantId();
        Map<String, Object> result = new LinkedHashMap<>(10);

        Map<String, Object> seat = whPhoneAuthService.quota(tenantId, 0L);
        result.put("seat", seat);

        List<WhCallRecord> records = currentMonthRecords(tenantId);
        int callCount = records.size();
        int connectedCount = 0;
        BigDecimal monthFee = BigDecimal.ZERO;
        for (WhCallRecord record : records) {
            if ("CONNECTED".equals(record.getStatus())) {
                connectedCount++;
            }
            monthFee = monthFee.add(record.getFee() == null ? BigDecimal.ZERO : record.getFee());
        }
        result.put("monthCallCount", callCount);
        result.put("monthConnectedCount", connectedCount);
        result.put("monthConnectRate", callCount == 0 ? 0 : (int) Math.round(connectedCount * 100.0 / callCount));
        result.put("monthFee", monthFee);

        // 本租户应用与坐席上限汇总
        LambdaQueryWrapper<WhPlatformApp> appWrapper = new LambdaQueryWrapper<>();
        appWrapper.eq(WhPlatformApp::getDeleteFlag, 0).eq(WhPlatformApp::getTenantId, tenantId);
        List<WhPlatformApp> apps = whPlatformAppMapper.selectList(appWrapper);
        int seatQuotaTotal = 0;
        for (WhPlatformApp app : apps) {
            seatQuotaTotal += app.getSeatQuota() == null ? 0 : app.getSeatQuota();
        }
        result.put("appCount", apps.size());
        result.put("seatQuotaTotal", seatQuotaTotal);

        // 待付账单
        LambdaQueryWrapper<WhBillingInvoice> invoiceWrapper = new LambdaQueryWrapper<>();
        invoiceWrapper.eq(WhBillingInvoice::getDeleteFlag, 0)
                .eq(WhBillingInvoice::getTenantId, tenantId)
                .eq(WhBillingInvoice::getStatus, "UNPAID");
        List<WhBillingInvoice> unpaid = whBillingInvoiceMapper.selectList(invoiceWrapper);
        BigDecimal unpaidAmount = BigDecimal.ZERO;
        for (WhBillingInvoice invoice : unpaid) {
            unpaidAmount = unpaidAmount.add(invoice.getTotalAmount() == null ? BigDecimal.ZERO : invoice.getTotalAmount());
        }
        result.put("unpaidInvoiceCount", unpaid.size());
        result.put("unpaidAmount", unpaidAmount);
        return BaseResult.ofSuccess(result);
    }

    /**
     * 当前租户/组织实际生效的线路绑定
     * <p>
     * 从运营概览搬到企业概览：企业管理员需要知道自己是走哪条线路、绑的哪个应用、
     * 坐席配额多少，出问题时能第一时间对上运营同学的口径。
     */
    @GetMapping("/binding")
    @ApiOperation("本租户/当前组织线路绑定")
    public BaseResult<Map<String, Object>> binding() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.putAll(whPlatformFactory.status());
        WhPlatformApp app = whPlatformResolver.currentApp();
        result.put("binding", app);
        WhPlatformAccount account = whPlatformResolver.accountOf(app);
        if (account != null) {
            // 密钥不回传明文，只给是否存在
            account.setAccessKey(account.getAccessKey() == null ? null : "******");
            account.setAccessSecret(account.getAccessSecret() == null ? null : "******");
        }
        result.put("account", account);
        return BaseResult.ofSuccess(result);
    }

    /**
     * 坐席与授权：分页（本租户）
     */
    @PostMapping("/auth/page")
    @ApiOperation("本租户坐席授权分页")
    public BaseResult<Page<WhPhoneAuthPageRespVo>> authPage(@RequestBody WhPhoneAuthPageReqVo reqVo) {
        // 租户一律取自登录态，前端传值无效
        reqVo.setTenantId(currentTenantId());
        return whPhoneAuthService.page(reqVo);
    }

    /**
     * 坐席与授权：保存（本租户）
     */
    @PostMapping("/auth/save")
    @ApiOperation("本租户坐席授权保存")
    public BaseResult<Integer> authSave(@RequestBody WhPhoneAuthSaveReqVo reqVo) {
        reqVo.setTenantId(currentTenantId());
        return whPhoneAuthService.save(reqVo);
    }

    /**
     * 坐席与授权：启用/停用
     */
    @PostMapping("/auth/toggleStatus")
    @ApiOperation("本租户坐席启用/停用")
    public BaseResult<Integer> authToggleStatus(@RequestParam Long id, @RequestParam Integer status) {
        return whPhoneAuthService.toggleStatus(id, status);
    }

    /**
     * 坐席与授权：删除
     */
    @PostMapping("/auth/delete")
    @ApiOperation("本租户坐席授权删除")
    public BaseResult<Integer> authDelete(@RequestParam Long id) {
        return whPhoneAuthService.delete(id);
    }

    /**
     * 坐席配额使用情况（本租户）
     */
    @GetMapping("/auth/quota")
    @ApiOperation("本租户坐席配额")
    public BaseResult<Map<String, Object>> authQuota(@RequestParam(required = false) Long orgId,
                                                     @RequestParam(required = false) Long appId) {
        return BaseResult.ofSuccess(whPhoneAuthService.quota(currentTenantId(), orgId, appId));
    }

    /**
     * 按应用汇总的坐席配额（本租户）：企业端新增授权时选应用、看还剩多少名额
     */
    @GetMapping("/auth/app-quotas")
    @ApiOperation("本租户各应用坐席配额与组织分布")
    public BaseResult<List<Map<String, Object>>> authAppQuotas() {
        return BaseResult.ofSuccess(whPhoneAuthService.appQuotas(currentTenantId()));
    }

    /**
     * 我的应用：本租户已分配应用与坐席配额（只读）
     */
    @GetMapping("/app/list")
    @ApiOperation("本租户应用与坐席")
    public BaseResult<List<WhPlatformApp>> appList() {
        Long tenantId = currentTenantId();
        LambdaQueryWrapper<WhPlatformApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPlatformApp::getDeleteFlag, 0).eq(WhPlatformApp::getTenantId, tenantId);
        List<WhPlatformApp> apps = whPlatformAppMapper.selectList(wrapper);
        // 实时占用：本租户启用中的授权，按绑定的应用归属
        LambdaQueryWrapper<WhPhoneAuth> authWrapper = new LambdaQueryWrapper<>();
        authWrapper.eq(WhPhoneAuth::getDeleteFlag, 0)
                .eq(WhPhoneAuth::getAuthStatus, 1)
                .eq(WhPhoneAuth::getTenantId, tenantId);
        List<WhPhoneAuth> auths = whPhoneAuthMapper.selectList(authWrapper);
        for (WhPlatformApp app : apps) {
            long orgId = app.getOrgId() == null ? 0L : app.getOrgId();
            int used = 0;
            for (WhPhoneAuth auth : auths) {
                if (auth.getAppId() != null) {
                    if (auth.getAppId().equals(app.getId())) {
                        used++;
                    }
                    continue;
                }
                // 未绑定应用的老数据，回退到组织口径
                long authOrg = auth.getOrgId() == null ? 0L : auth.getOrgId();
                if (orgId == 0L || authOrg == orgId) {
                    used++;
                }
            }
            app.setSeatUsed(used);
        }
        return BaseResult.ofSuccess(apps);
    }

    /**
     * 用量流水（本租户）
     */
    @PostMapping("/usage/page")
    @ApiOperation("本租户用量流水")
    public BaseResult<Page<WhBillingUsage>> usagePage(@RequestBody Map<String, Object> params) {
        Long tenantId = currentTenantId();
        long pageNum = toLong(params.get("pageNum"), 1);
        long pageSize = toLong(params.get("pageSize"), 10);
        Page<WhBillingUsage> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<WhBillingUsage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhBillingUsage::getDeleteFlag, 0).eq(WhBillingUsage::getTenantId, tenantId);
        if (params.get("orgId") != null && !String.valueOf(params.get("orgId")).isEmpty()) {
            wrapper.eq(WhBillingUsage::getOrgId, toLong(params.get("orgId"), 0));
        }
        wrapper.orderByDesc(WhBillingUsage::getId);
        return BaseResult.ofSuccess(whBillingUsageMapper.selectPage(page, wrapper));
    }

    /**
     * 账单（本租户）
     */
    @PostMapping("/invoice/page")
    @ApiOperation("本租户账单")
    public BaseResult<Page<WhBillingInvoice>> invoicePage(@RequestBody Map<String, Object> params) {
        Long tenantId = currentTenantId();
        long pageNum = toLong(params.get("pageNum"), 1);
        long pageSize = toLong(params.get("pageSize"), 10);
        Page<WhBillingInvoice> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<WhBillingInvoice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhBillingInvoice::getDeleteFlag, 0).eq(WhBillingInvoice::getTenantId, tenantId);
        if (params.get("status") != null && !String.valueOf(params.get("status")).isEmpty()) {
            wrapper.eq(WhBillingInvoice::getStatus, String.valueOf(params.get("status")));
        }
        if (params.get("period") != null && !String.valueOf(params.get("period")).isEmpty()) {
            wrapper.eq(WhBillingInvoice::getPeriod, String.valueOf(params.get("period")));
        }
        wrapper.orderByDesc(WhBillingInvoice::getId);
        return BaseResult.ofSuccess(whBillingInvoiceMapper.selectPage(page, wrapper));
    }

    /**
     * 当前登录租户，取不到时抛出可读错误
     */
    private Long currentTenantId() {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null || user.getTenantId() == null) {
            throw new IllegalStateException("无法确定当前所属企业，请重新从 ERP 进入");
        }
        return user.getTenantId();
    }

    /**
     * 本租户本月通话（通话记录表默认带租户隔离，这里再显式限定一次）
     */
    private List<WhCallRecord> currentMonthRecords(Long tenantId) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        Date monthStart = calendar.getTime();

        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        try {
            TenantIgnoreContext.setIgnore(true);
            LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhCallRecord::getDeleteFlag, 0)
                    .eq(WhCallRecord::getTenantId, tenantId)
                    .ge(WhCallRecord::getCallTime, monthStart);
            return whCallRecordMapper.selectList(wrapper);
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }
    }

    private static long toLong(Object value, long defaultValue) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(String.valueOf(value));
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }
}
