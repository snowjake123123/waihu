package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.dao.mapper.WhArrearsMapper;
import com.huake.erp.wh.dao.mapper.WhBillingInvoiceMapper;
import com.huake.erp.wh.dao.mapper.WhBillingRuleMapper;
import com.huake.erp.wh.dao.mapper.WhBillingUsageMapper;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAccountMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAppMapper;
import com.huake.erp.wh.dao.mapper.WhTenantAccountMapper;
import com.huake.erp.wh.entity.WhArrears;
import com.huake.erp.wh.entity.WhBillingInvoice;
import com.huake.erp.wh.entity.WhBillingRule;
import com.huake.erp.wh.entity.WhBillingUsage;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhPhoneAuth;
import com.huake.erp.wh.entity.WhPlatformAccount;
import com.huake.erp.wh.entity.WhPlatformApp;
import com.huake.erp.wh.entity.WhTenantAccount;
import com.huake.erp.wh.platform.WhPlatformFactory;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhBillingService;
import com.huake.erp.wh.service.WhBillService;
import com.huake.erp.wh.support.WhErpSelectorClient;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼平台控制台 Controller：云账号、应用与坐席分配、计费规则、用量流水、账单。
 *
 * <p>面向平台运营方：列表默认展示全部租户数据（可按 tenantId 过滤），
 * 便于「A公司用阿里云、B公司用腾讯云」「同一账号下为不同公司建不同应用」的统一运维。</p>
 *
 * @author mcf
 * @since 2026-11-20
 */
@RestController
@RequestMapping("/wh/platform")
@Api(tags = "外呼平台-控制台")
public class WhPlatformConsoleController {

    @Resource
    private WhPlatformAccountMapper whPlatformAccountMapper;

    @Resource
    private WhPlatformAppMapper whPlatformAppMapper;

    @Resource
    private WhBillingRuleMapper whBillingRuleMapper;

    @Resource
    private WhBillingUsageMapper whBillingUsageMapper;

    @Resource
    private WhBillingInvoiceMapper whBillingInvoiceMapper;

    @Resource
    private WhBillingService whBillingService;

    @Resource
    private WhBillService whBillService;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    @Resource
    private WhPlatformFactory whPlatformFactory;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhPhoneAuthMapper whPhoneAuthMapper;

    @Resource
    private WhErpSelectorClient whErpSelectorClient;

    @Resource
    private WhTenantAccountMapper whTenantAccountMapper;

    @Resource
    private WhArrearsMapper whArrearsMapper;

    /**
     * 下拉选项：线路商、计费模式、账单状态。
     *
     * @return 选项集合
     */
    @GetMapping("/options")
    @ApiOperation("平台控制台下拉选项")
    public BaseResult<Map<String, Object>> options() {
        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> providers = new ArrayList<>();
        providers.add(option("TENCENT_TCCC", "腾讯云联络中心 TCCC"));
        providers.add(option("ALI_CCC", "阿里云云呼叫中心"));
        providers.add(option("GENERIC_HTTP", "通用 HTTP 线路网关"));
        providers.add(option("MOCK", "本地联调（不真实拨号）"));
        result.put("providers", providers);

        List<Map<String, Object>> billingModes = new ArrayList<>();
        billingModes.add(option("MINUTE", "按分钟计费"));
        billingModes.add(option("SEAT", "按坐席包月"));
        billingModes.add(option("MONTHLY", "整租户包月"));
        billingModes.add(option("MINUTE_SEAT", "分钟费 + 坐席费"));
        result.put("billingModes", billingModes);

        List<Map<String, Object>> invoiceStatus = new ArrayList<>();
        invoiceStatus.add(option("UNPAID", "待支付"));
        invoiceStatus.add(option("PAID", "已支付"));
        invoiceStatus.add(option("VOID", "已作废"));
        result.put("invoiceStatus", invoiceStatus);
        return BaseResult.ofSuccess(result);
    }

    /**
     * 当前登录租户/组织实际生效的线路绑定。
     *
     * @return 绑定摘要 + 平台状态
     */
    @GetMapping("/current")
    @ApiOperation("当前租户/组织生效的线路绑定")
    public BaseResult<Map<String, Object>> current() {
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
     * 平台概览：账号/应用/坐席/本月用量/待付账单。
     *
     * @return 概览数据
     */
    @GetMapping("/overview")
    @ApiOperation("平台概览")
    public BaseResult<Map<String, Object>> overview(
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate) {
        Map<String, Object> result = new LinkedHashMap<>();
        LambdaQueryWrapper<WhPlatformAccount> accountWrapper = new LambdaQueryWrapper<>();
        accountWrapper.eq(WhPlatformAccount::getDeleteFlag, 0);
        List<WhPlatformAccount> accounts = whPlatformAccountMapper.selectList(accountWrapper);
        result.put("accountCount", accounts.size());

        LambdaQueryWrapper<WhPlatformApp> appWrapper = new LambdaQueryWrapper<>();
        appWrapper.eq(WhPlatformApp::getDeleteFlag, 0);
        List<WhPlatformApp> apps = whPlatformAppMapper.selectList(appWrapper);
        int seatQuota = 0;
        int seatUsed = 0;
        int seatLimit = 0;
        for (WhPlatformApp app : apps) {
            seatQuota += app.getSeatQuota() == null ? 0 : app.getSeatQuota();
            seatUsed += app.getSeatUsed() == null ? 0 : app.getSeatUsed();
        }
        for (WhPlatformAccount account : accounts) {
            seatLimit += account.getSeatLimit() == null ? 0 : account.getSeatLimit();
        }
        result.put("appCount", apps.size());
        result.put("seatQuota", seatQuota);
        result.put("seatUsed", seatUsed);
        result.put("seatLimit", seatLimit);
        result.put("providerCount", countProviders(accounts));

        // 日期范围：传入 startDate / endDate 时按范围统计，否则回落「本月」
        LocalDate rangeStart = parseDate(startDate);
        LocalDate rangeEnd = parseDate(endDate);
        boolean ranged = rangeStart != null && rangeEnd != null;
        if (ranged && rangeStart.isAfter(rangeEnd)) {
            LocalDate tmp = rangeStart;
            rangeStart = rangeEnd;
            rangeEnd = tmp;
        }
        String defaultPeriod = new SimpleDateFormat("yyyy-MM").format(new Date());
        String periodLabel = ranged
                ? YearMonth.from(rangeStart) + " ~ " + YearMonth.from(rangeEnd)
                : defaultPeriod;

        LambdaQueryWrapper<WhBillingUsage> usageWrapper = new LambdaQueryWrapper<>();
        usageWrapper.eq(WhBillingUsage::getDeleteFlag, 0);
        if (ranged) {
            usageWrapper.ge(WhBillingUsage::getUsageDate, toStartOfDay(rangeStart))
                    .lt(WhBillingUsage::getUsageDate, toStartOfDay(rangeEnd.plusDays(1)));
        } else {
            usageWrapper.eq(WhBillingUsage::getPeriod, defaultPeriod);
        }
        List<WhBillingUsage> usages = whBillingUsageMapper.selectList(usageWrapper);
        int calls = usages.size();
        int minutes = 0;
        BigDecimal amount = BigDecimal.ZERO;
        for (WhBillingUsage usage : usages) {
            minutes += usage.getBillableMinutes() == null ? 0 : usage.getBillableMinutes();
            amount = amount.add(usage.getAmount() == null ? BigDecimal.ZERO : usage.getAmount());
        }
        result.put("period", periodLabel);
        result.put("ranged", ranged);
        result.put("startDate", ranged ? rangeStart.toString() : null);
        result.put("endDate", ranged ? rangeEnd.toString() : null);
        result.put("monthCalls", calls);
        result.put("monthMinutes", minutes);
        result.put("monthAmount", amount);

        LambdaQueryWrapper<WhBillingInvoice> invoiceWrapper = new LambdaQueryWrapper<>();
        invoiceWrapper.eq(WhBillingInvoice::getStatus, "UNPAID").eq(WhBillingInvoice::getDeleteFlag, 0);
        List<WhBillingInvoice> invoices = whBillingInvoiceMapper.selectList(invoiceWrapper);
        BigDecimal unpaid = BigDecimal.ZERO;
        for (WhBillingInvoice invoice : invoices) {
            unpaid = unpaid.add(invoice.getTotalAmount() == null ? BigDecimal.ZERO : invoice.getTotalAmount());
        }
        result.put("unpaidInvoiceCount", invoices.size());
        result.put("unpaidAmount", unpaid);

        LambdaQueryWrapper<WhBillingRule> ruleWrapper = new LambdaQueryWrapper<>();
        ruleWrapper.eq(WhBillingRule::getStatus, 1).eq(WhBillingRule::getDeleteFlag, 0);
        result.put("ruleCount", whBillingRuleMapper.selectList(ruleWrapper).size());

        // ============================ 账单与用量计费统计 ============================
        List<String> recentPeriods = ranged ? periodsBetween(rangeStart, rangeEnd) : recentPeriods(6);
        LambdaQueryWrapper<WhBillingUsage> trendUsageWrapper = new LambdaQueryWrapper<>();
        trendUsageWrapper.in(WhBillingUsage::getPeriod, recentPeriods)
                .eq(WhBillingUsage::getDeleteFlag, 0);
        List<WhBillingUsage> trendUsages = whBillingUsageMapper.selectList(trendUsageWrapper);
        LambdaQueryWrapper<WhBillingInvoice> trendInvoiceWrapper = new LambdaQueryWrapper<>();
        trendInvoiceWrapper.in(WhBillingInvoice::getPeriod, recentPeriods)
                .eq(WhBillingInvoice::getDeleteFlag, 0);
        List<WhBillingInvoice> trendInvoices = whBillingInvoiceMapper.selectList(trendInvoiceWrapper);

        Map<String, Integer> trendCalls = new HashMap<>();
        Map<String, Integer> trendMinutes = new HashMap<>();
        Map<String, BigDecimal> trendAmount = new HashMap<>();
        Map<String, Integer> trendInvoiceCount = new HashMap<>();
        Map<String, BigDecimal> trendInvoiceAmount = new HashMap<>();
        Map<String, BigDecimal> trendPaidAmount = new HashMap<>();
        Map<String, BigDecimal> trendUnpaidAmount = new HashMap<>();
        for (WhBillingUsage usage : trendUsages) {
            String p = usage.getPeriod();
            if (!hasText(p)) {
                continue;
            }
            trendCalls.merge(p, 1, Integer::sum);
            trendMinutes.merge(p, usage.getBillableMinutes() == null ? 0 : usage.getBillableMinutes(), Integer::sum);
            trendAmount.merge(p, usage.getAmount() == null ? BigDecimal.ZERO : usage.getAmount(), BigDecimal::add);
        }
        for (WhBillingInvoice invoice : trendInvoices) {
            String p = invoice.getPeriod();
            if (!hasText(p) || "VOID".equals(invoice.getStatus())) {
                continue;
            }
            BigDecimal total = invoice.getTotalAmount() == null ? BigDecimal.ZERO : invoice.getTotalAmount();
            trendInvoiceCount.merge(p, 1, Integer::sum);
            trendInvoiceAmount.merge(p, total, BigDecimal::add);
            if ("PAID".equals(invoice.getStatus())) {
                trendPaidAmount.merge(p, total, BigDecimal::add);
            } else {
                trendUnpaidAmount.merge(p, total, BigDecimal::add);
            }
        }
        List<Map<String, Object>> trend = new ArrayList<>(recentPeriods.size());
        for (String p : recentPeriods) {
            Map<String, Object> item = new LinkedHashMap<>();
            BigDecimal invoiceAmount = trendInvoiceAmount.getOrDefault(p, BigDecimal.ZERO);
            BigDecimal paidAmount = trendPaidAmount.getOrDefault(p, BigDecimal.ZERO);
            item.put("period", p);
            item.put("calls", trendCalls.getOrDefault(p, 0));
            item.put("minutes", trendMinutes.getOrDefault(p, 0));
            item.put("amount", trendAmount.getOrDefault(p, BigDecimal.ZERO));
            item.put("invoiceCount", trendInvoiceCount.getOrDefault(p, 0));
            item.put("invoiceAmount", invoiceAmount);
            item.put("paidAmount", paidAmount);
            item.put("unpaidAmount", trendUnpaidAmount.getOrDefault(p, BigDecimal.ZERO));
            item.put("collectRate", rate(paidAmount, invoiceAmount));
            trend.add(item);
        }
        result.put("trend", trend);

        // 账单与回款：未传范围时取当月，传了范围时按范围内各账期汇总
        String currentPeriod = ranged ? periodLabel : recentPeriods.get(recentPeriods.size() - 1);
        BigDecimal curInvoiceAmount = BigDecimal.ZERO;
        BigDecimal curPaidAmount = BigDecimal.ZERO;
        BigDecimal curUnpaidAmount = BigDecimal.ZERO;
        int curInvoiceCount = 0;
        for (String p : recentPeriods) {
            if (ranged || p.equals(currentPeriod)) {
                curInvoiceAmount = curInvoiceAmount.add(trendInvoiceAmount.getOrDefault(p, BigDecimal.ZERO));
                curPaidAmount = curPaidAmount.add(trendPaidAmount.getOrDefault(p, BigDecimal.ZERO));
                curUnpaidAmount = curUnpaidAmount.add(trendUnpaidAmount.getOrDefault(p, BigDecimal.ZERO));
                curInvoiceCount += trendInvoiceCount.getOrDefault(p, 0);
            }
        }
        Map<String, Object> billing = new LinkedHashMap<>();
        billing.put("period", currentPeriod);
        billing.put("invoiceCount", curInvoiceCount);
        billing.put("invoiceAmount", curInvoiceAmount);
        billing.put("paidAmount", curPaidAmount);
        billing.put("unpaidAmount", curUnpaidAmount);
        billing.put("collectRate", rate(curPaidAmount, curInvoiceAmount));
        billing.put("monthAmount", amount);

        // 全平台欠费（含历史账期）：欠费租户数与欠费总额
        LambdaQueryWrapper<WhBillingInvoice> arrearWrapper = new LambdaQueryWrapper<>();
        arrearWrapper.eq(WhBillingInvoice::getStatus, "UNPAID").eq(WhBillingInvoice::getDeleteFlag, 0);
        List<WhBillingInvoice> arrearInvoices = whBillingInvoiceMapper.selectList(arrearWrapper);
        BigDecimal arrearAmount = BigDecimal.ZERO;
        List<Long> arrearTenantIds = new ArrayList<>();
        for (WhBillingInvoice invoice : arrearInvoices) {
            arrearAmount = arrearAmount.add(invoice.getTotalAmount() == null ? BigDecimal.ZERO : invoice.getTotalAmount());
            if (invoice.getTenantId() != null && !arrearTenantIds.contains(invoice.getTenantId())) {
                arrearTenantIds.add(invoice.getTenantId());
            }
        }
        billing.put("arrearAmount", arrearAmount);
        billing.put("arrearTenantCount", arrearTenantIds.size());
        result.put("billing", billing);

        // 本月用量 TOP 租户（按用量金额降序）
        Map<Long, Map<String, Object>> tenantAgg = new LinkedHashMap<>();
        for (WhBillingUsage usage : usages) {
            Long tenantId = usage.getTenantId();
            if (tenantId == null) {
                continue;
            }
            Map<String, Object> agg = tenantAgg.get(tenantId);
            if (agg == null) {
                agg = new LinkedHashMap<>();
                agg.put("tenantId", tenantId);
                agg.put("calls", 0);
                agg.put("minutes", 0);
                agg.put("amount", BigDecimal.ZERO);
                tenantAgg.put(tenantId, agg);
            }
            agg.put("calls", (Integer) agg.get("calls") + 1);
            agg.put("minutes", (Integer) agg.get("minutes") + (usage.getBillableMinutes() == null ? 0 : usage.getBillableMinutes()));
            agg.put("amount", ((BigDecimal) agg.get("amount")).add(usage.getAmount() == null ? BigDecimal.ZERO : usage.getAmount()));
        }
        List<Map<String, Object>> tenantTop = new ArrayList<>(tenantAgg.values());
        tenantTop.sort((a, b) -> ((BigDecimal) b.get("amount")).compareTo((BigDecimal) a.get("amount")));
        if (tenantTop.size() > 6) {
            tenantTop = new ArrayList<>(tenantTop.subList(0, 6));
        }
        result.put("tenantTop", tenantTop);
        result.put("monthTenantCount", tenantAgg.size());
        return BaseResult.ofSuccess(result);
    }

    // ============================ 云账号 ============================

    @PostMapping("/account/page")
    @ApiOperation("云账号分页")
    public BaseResult<Page<WhPlatformAccount>> accountPage(@RequestBody Map<String, Object> params) {
        Page<WhPlatformAccount> page = new Page<>(pageNum(params), pageSize(params));
        LambdaQueryWrapper<WhPlatformAccount> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPlatformAccount::getDeleteFlag, 0);
        if (hasText(params.get("provider"))) {
            wrapper.eq(WhPlatformAccount::getProvider, params.get("provider"));
        }
        if (hasText(params.get("tenantId"))) {
            wrapper.eq(WhPlatformAccount::getTenantId, toLong(params.get("tenantId")));
        }
        if (hasText(params.get("keyword"))) {
            wrapper.like(WhPlatformAccount::getAccountName, params.get("keyword"));
        }
        wrapper.orderByDesc(WhPlatformAccount::getId);
        Page<WhPlatformAccount> result = whPlatformAccountMapper.selectPage(page, wrapper);
        // 密钥脱敏：列表只给前后各 4 位，完整值不出接口，编辑时留空表示不修改
        for (WhPlatformAccount account : result.getRecords()) {
            account.setAccessKey(maskKey(account.getAccessKey()));
            account.setAccessSecret(account.getAccessSecret() == null ? null : "******");
        }
        return BaseResult.ofSuccess(result);
    }

    @PostMapping("/account/save")
    @ApiOperation("新增/编辑云账号")
    public BaseResult<WhPlatformAccount> accountSave(@RequestBody WhPlatformAccount account) {
        if (!hasText(account.getProvider()) || !hasText(account.getAccountName())) {
            return BaseResult.ofFail(4600, "线路商和账号名称不能为空");
        }
        if (account.getId() == null) {
            if (account.getTenantId() == null) {
                account.setTenantId(whPlatformResolver.currentTenantId());
            }
            account.setStatus(account.getStatus() == null ? 1 : account.getStatus());
            account.setSeatLimit(account.getSeatLimit() == null ? 0 : account.getSeatLimit());
            account.setCreateTime(new Date());
            account.setDeleteFlag(0);
            whPlatformAccountMapper.insert(account);
        } else {
            WhPlatformAccount exist = whPlatformAccountMapper.selectById(account.getId());
            if (exist == null) {
                return BaseResult.ofFail(4600, "账号不存在");
            }
            // 未填密钥、或回传的是脱敏值（含 ****）时保留原值，避免编辑其他字段把密钥清空或写成掩码
            if (!hasText(account.getAccessKey()) || account.getAccessKey().contains("****")) {
                account.setAccessKey(exist.getAccessKey());
            }
            if (!hasText(account.getAccessSecret()) || account.getAccessSecret().contains("****")) {
                account.setAccessSecret(exist.getAccessSecret());
            }
            account.setUpdateTime(new Date());
            whPlatformAccountMapper.updateById(account);
        }
        return BaseResult.ofSuccess(account);
    }

    @PostMapping("/account/delete/{id}")
    @ApiOperation("删除云账号（存在应用时不可删除）")
    public BaseResult<String> accountDelete(@PathVariable Long id) {
        LambdaQueryWrapper<WhPlatformApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPlatformApp::getAccountId, id).eq(WhPlatformApp::getDeleteFlag, 0);
        if (whPlatformAppMapper.selectCount(wrapper) > 0) {
            return BaseResult.ofFail(4600, "该账号下还有应用，请先删除应用");
        }
        WhPlatformAccount account = whPlatformAccountMapper.selectById(id);
        if (account == null) {
            return BaseResult.ofFail(4600, "账号不存在");
        }
        // 唯一键 uk_account 含 delete_flag，逻辑删除前先把名称改成唯一值，
        // 否则同一名称的账号被删两次会撞唯一键，接口直接报系统繁忙
        account.setAccountName(releaseName(account.getAccountName(), account.getId()));
        whPlatformAccountMapper.updateById(account);
        whPlatformAccountMapper.deleteById(id);
        return BaseResult.ofSuccess("已删除");
    }

    /**
     * 生成释放唯一键的名称：原名截断后拼接 #del#{id}
     * <p>
     * 逻辑删除表的唯一键包含 delete_flag，同一条名称第二次被软删会冲突，
     * 因此删除前把标识字段改成唯一的释放值。
     *
     * @param original 原名称
     * @param id       主键
     * @return 唯一名称
     */
    private static String releaseName(String original, Long id) {
        String name = original == null ? "" : original;
        if (name.length() > 30) {
            name = name.substring(0, 30);
        }
        return name + "#del#" + id;
    }

    // ============================ 应用与坐席 ============================

    @PostMapping("/app/page")
    @ApiOperation("应用分页")
    public BaseResult<Page<WhPlatformApp>> appPage(@RequestBody Map<String, Object> params) {
        Page<WhPlatformApp> page = new Page<>(pageNum(params), pageSize(params));
        LambdaQueryWrapper<WhPlatformApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPlatformApp::getDeleteFlag, 0);
        if (hasText(params.get("tenantId"))) {
            wrapper.eq(WhPlatformApp::getTenantId, toLong(params.get("tenantId")));
        }
        if (hasText(params.get("accountId"))) {
            wrapper.eq(WhPlatformApp::getAccountId, toLong(params.get("accountId")));
        }
        if (hasText(params.get("provider"))) {
            wrapper.eq(WhPlatformApp::getProvider, params.get("provider"));
        }
        if (hasText(params.get("keyword"))) {
            wrapper.like(WhPlatformApp::getAppName, params.get("keyword"));
        }
        wrapper.orderByDesc(WhPlatformApp::getId);

        Page<WhPlatformApp> resultPage = whPlatformAppMapper.selectPage(page, wrapper);
        // 「已用坐席」不再人工维护，统一由电话授权中启用中的记录实时统计
        Map<Long, Integer> seatsByTenant = new java.util.HashMap<>(8);
        Map<String, Integer> seatsByOrg = new java.util.HashMap<>(8);
        Map<Long, Integer> seatsByApp = new java.util.HashMap<>(8);
        loadSeatUsage(seatsByTenant, seatsByOrg, seatsByApp);
        for (WhPlatformApp app : resultPage.getRecords()) {
            app.setSeatUsed(usedSeats(app, seatsByTenant, seatsByOrg, seatsByApp));
        }
        return BaseResult.ofSuccess(resultPage);
    }

    /**
     * 汇总启用中的电话授权：按租户、按租户+组织、按应用分别计数。
     * <p>
     * 授权未绑定应用（升级前老数据）时，按「组织绑定的应用」归属；
     * 组织也没绑定时，只有该租户仅一个应用才整体计入，避免多个应用重复计算。
     */
    private void loadSeatUsage(Map<Long, Integer> seatsByTenant, Map<String, Integer> seatsByOrg, Map<Long, Integer> seatsByApp) {
        List<WhPlatformApp> apps = whPlatformAppMapper.selectList(new LambdaQueryWrapper<WhPlatformApp>()
                .eq(WhPlatformApp::getDeleteFlag, 0));
        Map<String, Long> appByOrg = new java.util.HashMap<>(8);
        Map<Long, Long> singleAppByTenant = new java.util.HashMap<>(8);
        Map<Long, Integer> appCountByTenant = new java.util.HashMap<>(8);
        Map<Long, Long> firstAppByTenant = new java.util.HashMap<>(8);
        for (WhPlatformApp app : apps) {
            if (app.getTenantId() == null) {
                continue;
            }
            if (app.getOrgId() != null && app.getOrgId() > 0) {
                appByOrg.put(app.getTenantId() + ":" + app.getOrgId(), app.getId());
            }
            appCountByTenant.merge(app.getTenantId(), 1, Integer::sum);
            firstAppByTenant.putIfAbsent(app.getTenantId(), app.getId());
        }
        for (Map.Entry<Long, Integer> e : appCountByTenant.entrySet()) {
            if (e.getValue() != null && e.getValue() == 1) {
                singleAppByTenant.put(e.getKey(), firstAppByTenant.get(e.getKey()));
            }
        }

        LambdaQueryWrapper<WhPhoneAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPhoneAuth::getDeleteFlag, 0).eq(WhPhoneAuth::getAuthStatus, 1);
        List<WhPhoneAuth> list = whPhoneAuthMapper.selectList(wrapper);
        for (WhPhoneAuth auth : list) {
            Long tenantId = auth.getTenantId();
            if (tenantId == null) {
                continue;
            }
            long orgId = auth.getOrgId() == null ? 0L : auth.getOrgId();
            seatsByTenant.merge(tenantId, 1, Integer::sum);
            seatsByOrg.merge(tenantId + ":" + orgId, 1, Integer::sum);
            Long appId = auth.getAppId();
            if (appId == null || appId <= 0) {
                appId = appByOrg.get(tenantId + ":" + orgId);
            }
            if (appId == null || appId <= 0) {
                appId = singleAppByTenant.get(tenantId);
            }
            if (appId != null && appId > 0) {
                seatsByApp.merge(appId, 1, Integer::sum);
            }
        }
    }

    /**
     * 某个应用的已用坐席数：按「绑定该应用」的启用授权统计（含按组织归属的老数据）
     */
    private int usedSeats(WhPlatformApp app, Map<Long, Integer> seatsByTenant, Map<String, Integer> seatsByOrg,
                          Map<Long, Integer> seatsByApp) {
        if (app == null || app.getId() == null) {
            return 0;
        }
        return seatsByApp.getOrDefault(app.getId(), 0);
    }

    @PostMapping("/app/save")
    @ApiOperation("新增/编辑应用（按租户分配，独立坐席配额）")
    public BaseResult<WhPlatformApp> appSave(@RequestBody WhPlatformApp app) {
        if (app.getAccountId() == null) {
            return BaseResult.ofFail(4600, "请选择云账号");
        }
        WhPlatformAccount account = whPlatformAccountMapper.selectById(app.getAccountId());
        if (account == null) {
            return BaseResult.ofFail(4600, "云账号不存在");
        }
        if (!hasText(app.getAppId()) || !hasText(app.getAppName())) {
            return BaseResult.ofFail(4600, "应用标识和应用名称不能为空");
        }
        if (app.getTenantId() == null || app.getTenantId() <= 0) {
            return BaseResult.ofFail(4600, "请选择分配给哪个租户");
        }
        app.setProvider(account.getProvider());
        // 运营端只在租户维度分配应用与坐席总数：组织维度下放到企业后台的坐席授权
        app.setOrgId(0L);
        app.setOrgName("");
        app.setSeatQuota(app.getSeatQuota() == null ? 0 : app.getSeatQuota());
        // 已用坐席由电话授权数据实时统计，这里不再接收前端传值，避免出现"手工填一个已用数"的误解
        app.setSeatUsed(0);
        // 同一租户下同一应用唯一（一个租户可以分配多个应用，但同一个应用不能重复分配）
        LambdaQueryWrapper<WhPlatformApp> uniqueWrapper = new LambdaQueryWrapper<>();
        uniqueWrapper.eq(WhPlatformApp::getTenantId, app.getTenantId())
                .eq(WhPlatformApp::getAppId, app.getAppId())
                .eq(WhPlatformApp::getDeleteFlag, 0)
                .ne(app.getId() != null, WhPlatformApp::getId, app.getId())
                .last("limit 1");
        if (whPlatformAppMapper.selectOne(uniqueWrapper) != null) {
            return BaseResult.ofFail(4600, "该租户已分配过同一应用，请直接编辑原应用或换一个应用标识");
        }
        // 账号总坐席上限校验
        if (account.getSeatLimit() != null && account.getSeatLimit() > 0) {
            LambdaQueryWrapper<WhPlatformApp> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhPlatformApp::getAccountId, account.getId())
                    .eq(WhPlatformApp::getDeleteFlag, 0)
                    .ne(app.getId() != null, WhPlatformApp::getId, app.getId());
            int used = 0;
            for (WhPlatformApp item : whPlatformAppMapper.selectList(wrapper)) {
                used += item.getSeatQuota() == null ? 0 : item.getSeatQuota();
            }
            if (used + app.getSeatQuota() > account.getSeatLimit()) {
                return BaseResult.ofFail(4600, "超过该云账号总坐席上限（" + account.getSeatLimit() + "），当前已分配 " + used);
            }
        }
        if (app.getId() == null) {
            app.setStatus(app.getStatus() == null ? 1 : app.getStatus());
            app.setForceUseMobile(app.getForceUseMobile() == null ? 1 : app.getForceUseMobile());
            app.setCreateTime(new Date());
            app.setDeleteFlag(0);
            whPlatformAppMapper.insert(app);
        } else {
            app.setUpdateTime(new Date());
            whPlatformAppMapper.updateById(app);
        }
        return BaseResult.ofSuccess(app);
    }

    /**
     * 按租户/组织从 ERP 主数据取组织名称，ERP 不可用时返回空串（不覆盖库里已有值）
     */
    private String resolveOrgName(Long tenantId, Long orgId) {
        if (orgId == null || orgId <= 0 || !whErpSelectorClient.enabled()) {
            return "";
        }
        try {
            Map<String, String> params = new HashMap<>(2);
            params.put("tenantId", tenantId == null ? "" : String.valueOf(tenantId));
            List<Map<String, Object>> orgs = whErpSelectorClient.fetch("/wh/selector/orgs", params);
            if (orgs == null) {
                return "";
            }
            for (Map<String, Object> row : orgs) {
                Object id = row.get("orgId");
                if (id == null) {
                    id = row.get("orgid");
                }
                if (id == null || !String.valueOf(orgId).equals(String.valueOf(id))) {
                    continue;
                }
                Object name = row.get("orgName");
                if (name == null) {
                    name = row.get("orgname");
                }
                return name == null ? "" : String.valueOf(name);
            }
        } catch (Exception e) {
            // 组织名称只是展示字段，取不到不影响应用分配
            return "";
        }
        return "";
    }

    @PostMapping("/app/delete/{id}")
    @ApiOperation("删除应用")
    public BaseResult<String> appDelete(@PathVariable Long id) {
        WhPlatformApp app = whPlatformAppMapper.selectById(id);
        if (app == null) {
            return BaseResult.ofFail(4600, "应用不存在");
        }
        // 唯一键 uk_app 含 delete_flag，逻辑删除前把应用标识改成唯一值，避免重复删除冲突
        app.setAppId(releaseName(app.getAppId(), app.getId()));
        whPlatformAppMapper.updateById(app);
        whPlatformAppMapper.deleteById(id);
        return BaseResult.ofSuccess("已删除");
    }

    // ============================ 计费规则 ============================

    @PostMapping("/rule/page")
    @ApiOperation("计费规则分页")
    public BaseResult<Page<WhBillingRule>> rulePage(@RequestBody Map<String, Object> params) {
        Page<WhBillingRule> page = new Page<>(pageNum(params), pageSize(params));
        LambdaQueryWrapper<WhBillingRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhBillingRule::getDeleteFlag, 0);
        if (hasText(params.get("tenantId"))) {
            wrapper.eq(WhBillingRule::getTenantId, toLong(params.get("tenantId")));
        }
        if (hasText(params.get("billingMode"))) {
            wrapper.eq(WhBillingRule::getBillingMode, params.get("billingMode"));
        }
        wrapper.orderByDesc(WhBillingRule::getPriority).orderByDesc(WhBillingRule::getId);
        return BaseResult.ofSuccess(whBillingRuleMapper.selectPage(page, wrapper));
    }

    @PostMapping("/rule/save")
    @ApiOperation("新增/编辑计费规则")
    public BaseResult<WhBillingRule> ruleSave(@RequestBody Map<String, Object> params) {
        WhBillingRule rule = new WhBillingRule();
        if (hasText(params.get("id"))) {
            rule = whBillingRuleMapper.selectById(toLong(params.get("id")));
            if (rule == null) {
                return BaseResult.ofFail(4600, "规则不存在");
            }
        } else {
            rule.setCreateTime(new Date());
            rule.setDeleteFlag(0);
        }
        Long tenantId = hasText(params.get("tenantId")) ? toLong(params.get("tenantId")) : whPlatformResolver.currentTenantId();
        if (tenantId == null) {
            return BaseResult.ofFail(4600, "请选择计费对象租户");
        }
        String mode = str(params.get("billingMode"));
        if (!hasText(mode)) {
            return BaseResult.ofFail(4600, "请选择计费模式");
        }
        String upper = mode.trim().toUpperCase();
        if (!"MINUTE".equals(upper) && !"SEAT".equals(upper) && !"MONTHLY".equals(upper) && !"MINUTE_SEAT".equals(upper)) {
            return BaseResult.ofFail(4600, "计费模式只支持 MINUTE / SEAT / MONTHLY / MINUTE_SEAT");
        }
        rule.setTenantId(tenantId);
        rule.setOrgId(hasText(params.get("orgId")) ? toLong(params.get("orgId")) : 0L);
        rule.setOrgName(str(params.get("orgName")));
        rule.setRuleName(hasText(params.get("ruleName")) ? str(params.get("ruleName")) : "未命名规则");
        rule.setBillingMode(upper);
        rule.setUnitPrice(decimal(params.get("unitPrice"), new BigDecimal("0.15")));
        rule.setSeatPrice(decimal(params.get("seatPrice"), BigDecimal.ZERO));
        rule.setMonthlyFee(decimal(params.get("monthlyFee"), BigDecimal.ZERO));
        rule.setMinCharge(decimal(params.get("minCharge"), BigDecimal.ZERO));
        rule.setFreeMinutes(hasText(params.get("freeMinutes")) ? Integer.parseInt(params.get("freeMinutes").toString()) : 0);
        rule.setPriority(hasText(params.get("priority")) ? Integer.parseInt(params.get("priority").toString()) : 0);
        rule.setStatus(hasText(params.get("status")) ? Integer.parseInt(params.get("status").toString()) : 1);
        rule.setBillingCycle("MONTH");
        rule.setEffectiveFrom(date(params.get("effectiveFrom")));
        rule.setEffectiveTo(date(params.get("effectiveTo")));
        rule.setRemark(str(params.get("remark")));
        rule.setUpdateTime(new Date());
        if (rule.getId() == null) {
            whBillingRuleMapper.insert(rule);
        } else {
            whBillingRuleMapper.updateById(rule);
        }
        return BaseResult.ofSuccess(rule);
    }

    @PostMapping("/rule/delete/{id}")
    @ApiOperation("删除计费规则")
    public BaseResult<String> ruleDelete(@PathVariable Long id) {
        whBillingRuleMapper.deleteById(id);
        return BaseResult.ofSuccess("已删除");
    }

    // ============================ 用量与账单 ============================

    @PostMapping("/usage/page")
    @ApiOperation("用量流水分页")
    public BaseResult<Page<WhBillingUsage>> usagePage(@RequestBody Map<String, Object> params) {
        Page<WhBillingUsage> page = new Page<>(pageNum(params), pageSize(params));
        LambdaQueryWrapper<WhBillingUsage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhBillingUsage::getDeleteFlag, 0);
        if (hasText(params.get("tenantId"))) {
            wrapper.eq(WhBillingUsage::getTenantId, toLong(params.get("tenantId")));
        }
        if (hasText(params.get("orgId"))) {
            wrapper.eq(WhBillingUsage::getOrgId, toLong(params.get("orgId")));
        }
        if (hasText(params.get("period"))) {
            wrapper.eq(WhBillingUsage::getPeriod, params.get("period"));
        }
        if (hasText(params.get("callNo"))) {
            wrapper.like(WhBillingUsage::getCallNo, params.get("callNo"));
        }
        wrapper.orderByDesc(WhBillingUsage::getId);
        return BaseResult.ofSuccess(whBillingUsageMapper.selectPage(page, wrapper));
    }

    @PostMapping("/invoice/page")
    @ApiOperation("账单分页")
    public BaseResult<Page<WhBillingInvoice>> invoicePage(@RequestBody Map<String, Object> params) {
        Page<WhBillingInvoice> page = new Page<>(pageNum(params), pageSize(params));
        LambdaQueryWrapper<WhBillingInvoice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhBillingInvoice::getDeleteFlag, 0);
        if (hasText(params.get("tenantId"))) {
            wrapper.eq(WhBillingInvoice::getTenantId, toLong(params.get("tenantId")));
        }
        if (hasText(params.get("period"))) {
            wrapper.eq(WhBillingInvoice::getPeriod, params.get("period"));
        }
        if (hasText(params.get("status"))) {
            wrapper.eq(WhBillingInvoice::getStatus, params.get("status"));
        }
        wrapper.orderByDesc(WhBillingInvoice::getPeriod).orderByDesc(WhBillingInvoice::getId);
        return BaseResult.ofSuccess(whBillingInvoiceMapper.selectPage(page, wrapper));
    }

    @PostMapping("/invoice/generate")
    @ApiOperation("生成/重算账单（含勾稽校验，dryRun 只试算）")
    public BaseResult<Map<String, Object>> invoiceGenerate(@RequestBody Map<String, Object> params) {
        Long tenantId = hasText(params.get("tenantId")) ? toLong(params.get("tenantId")) : whPlatformResolver.currentTenantId();
        if (tenantId == null) {
            return BaseResult.ofFail(4600, "请选择租户");
        }
        Long orgId = hasText(params.get("orgId")) ? toLong(params.get("orgId")) : 0L;
        String period = hasText(params.get("period"))
                ? str(params.get("period")) : new SimpleDateFormat("yyyy-MM").format(new Date());
        if (!period.matches("\\d{4}-\\d{2}")) {
            return BaseResult.ofFail(4600, "账期格式应为 yyyy-MM");
        }
        boolean dryRun = params.get("dryRun") != null && Boolean.parseBoolean(params.get("dryRun").toString());
        try {
            return BaseResult.ofSuccess(whBillService.generate(tenantId, orgId, period, dryRun,
                    str(params.get("orgName")), null, null));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return BaseResult.ofFail(4600, e.getMessage());
        }
    }

    @PostMapping("/invoice/pay/{id}")
    @ApiOperation("确认账单收款")
    public BaseResult<String> invoicePay(@PathVariable Long id) {
        if (!whBillingService.payInvoice(id)) {
            return BaseResult.ofFail(4600, "账单不存在");
        }
        return BaseResult.ofSuccess("已标记为已支付");
    }

    /**
     * 按当前规则为历史通话补落用量（升级后补账，幂等）。
     *
     * @param params tenantId / orgId / limit
     * @return 补账条数
     */
    @PostMapping("/usage/backfill")
    @ApiOperation("历史通话补落用量")
    public BaseResult<Map<String, Object>> usageBackfill(@RequestBody Map<String, Object> params) {
        Long tenantId = hasText(params.get("tenantId")) ? toLong(params.get("tenantId")) : whPlatformResolver.currentTenantId();
        Long orgId = hasText(params.get("orgId")) ? toLong(params.get("orgId")) : 0L;
        int limit = hasText(params.get("limit")) ? Integer.parseInt(params.get("limit").toString()) : 200;
        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallRecord::getTenantId, tenantId)
                .eq(WhCallRecord::getDeleteFlag, 0)
                .orderByDesc(WhCallRecord::getId)
                .last("limit " + limit);
        // 平台方可能为其它租户补账，临时忽略租户过滤（通话记录表本身不在忽略清单内）
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        List<WhCallRecord> records;
        try {
            TenantIgnoreContext.setIgnore(true);
            records = whCallRecordMapper.selectList(wrapper);
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }
        int count = whBillingService.backfillUsage(tenantId, orgId, records);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("backfilled", count);
        result.put("scanned", records.size());
        return BaseResult.ofSuccess(result);
    }

    private int countProviders(List<WhPlatformAccount> accounts) {
        java.util.Set<String> providers = new java.util.HashSet<>();
        for (WhPlatformAccount account : accounts) {
            if (account.getProvider() != null) {
                providers.add(account.getProvider());
            }
        }
        return providers.size();
    }

    private Map<String, Object> option(String value, String label) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("value", value);
        item.put("label", label);
        return item;
    }

    private int pageNum(Map<String, Object> params) {
        return params.get("pageNum") == null ? 1 : Integer.parseInt(params.get("pageNum").toString());
    }

    private int pageSize(Map<String, Object> params) {
        return params.get("pageSize") == null ? 10 : Integer.parseInt(params.get("pageSize").toString());
    }

    private boolean hasText(Object value) {
        return value != null && StringUtils.hasText(value.toString());
    }

    /**
     * 访问密钥脱敏：保留前 4 后 4 位，中间打码；长度不足 8 位直接全掩码。
     * 完整密钥只留在库里，接口与页面都不回传。
     */
    private String maskKey(String key) {
        if (!hasText(key)) {
            return key;
        }
        String value = key.trim();
        if (value.length() <= 8) {
            return "****";
        }
        return value.substring(0, 4) + "****" + value.substring(value.length() - 4);
    }

    private String str(Object value) {
        return value == null ? null : value.toString();
    }

    private Long toLong(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        return Long.parseLong(value.toString().trim());
    }

    private BigDecimal decimal(Object value, BigDecimal defaultValue) {
        if (value == null || value.toString().trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return new BigDecimal(value.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private Date date(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        try {
            return new SimpleDateFormat("yyyy-MM-dd").parse(value.toString().trim());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 最近 N 个账期（含当月），升序，格式 yyyy-MM
     */
    private static List<String> recentPeriods(int months) {
        List<String> periods = new ArrayList<>(months);
        YearMonth now = YearMonth.now();
        for (int i = months - 1; i >= 0; i--) {
            periods.add(now.minusMonths(i).toString());
        }
        return periods;
    }

    /**
     * 解析 yyyy-MM-dd，格式非法或为空时返回 null
     */
    private static LocalDate parseDate(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static Date toStartOfDay(LocalDate date) {
        return Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    /**
     * 起止日期覆盖的账期列表，最多 24 个月，避免范围过大拖垮查询
     */
    private static List<String> periodsBetween(LocalDate start, LocalDate end) {
        List<String> periods = new ArrayList<>();
        YearMonth cur = YearMonth.from(start);
        YearMonth last = YearMonth.from(end);
        int guard = 0;
        while (!cur.isAfter(last) && guard < 24) {
            periods.add(cur.toString());
            cur = cur.plusMonths(1);
            guard++;
        }
        if (periods.isEmpty()) {
            periods.add(YearMonth.from(start).toString());
        }
        return periods;
    }

    /**
     * 百分比：分母为 0 时返回 0，保留一位小数
     */
    private static BigDecimal rate(BigDecimal part, BigDecimal total) {
        if (total == null || total.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return part.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP);
    }

    // ==================== 租户资金账户与欠费 ====================

    @PostMapping("/tenant-account/page")
    @ApiOperation("租户资金账户分页：余额、信用额度、累计欠费")
    public BaseResult<Page<WhTenantAccount>> tenantAccountPage(@RequestBody Map<String, Object> params) {
        Page<WhTenantAccount> page = new Page<>(pageNum(params), pageSize(params));
        LambdaQueryWrapper<WhTenantAccount> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhTenantAccount::getDeleteFlag, 0);
        if (hasText(params.get("tenantId"))) {
            wrapper.eq(WhTenantAccount::getTenantId, toLong(params.get("tenantId")));
        }
        if (hasText(params.get("keyword"))) {
            wrapper.like(WhTenantAccount::getTenantName, params.get("keyword"));
        }
        wrapper.orderByDesc(WhTenantAccount::getArrearsAmount).orderByDesc(WhTenantAccount::getId);
        return BaseResult.ofSuccess(whTenantAccountMapper.selectPage(page, wrapper));
    }

    @GetMapping("/tenant-account/detail")
    @ApiOperation("单个租户资金账户详情（含欠费明细数）")
    public BaseResult<Map<String, Object>> tenantAccountDetail(@RequestParam Long tenantId) {
        WhTenantAccount account = whBillingService.findOrCreateAccount(tenantId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("account", account);
        LambdaQueryWrapper<WhArrears> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhArrears::getTenantId, tenantId)
                .eq(WhArrears::getStatus, "UNPAID")
                .eq(WhArrears::getDeleteFlag, 0);
        result.put("unpaidCount", whArrearsMapper.selectCount(wrapper));
        result.put("dialable", whBillingService.checkDialable(tenantId) == null);
        return BaseResult.ofSuccess(result);
    }

    @PostMapping("/tenant-account/save")
    @ApiOperation("充值 / 调整信用额度 / 核销欠费")
    public BaseResult<WhTenantAccount> tenantAccountSave(@RequestBody Map<String, Object> params) {
        Long tenantId = toLong(params.get("tenantId"));
        if (tenantId == null || tenantId <= 0) {
            return BaseResult.ofFail(4600, "请选择租户");
        }
        WhTenantAccount account = whBillingService.findOrCreateAccount(tenantId);
        if (account == null) {
            return BaseResult.ofFail(4600, "租户资金账户创建失败");
        }
        BigDecimal recharge = decimal(params.get("recharge"), BigDecimal.ZERO);
        BigDecimal payArrears = decimal(params.get("payArrears"), BigDecimal.ZERO);
        BigDecimal creditLimit = params.get("creditLimit") == null ? null : decimal(params.get("creditLimit"), null);

        if (recharge.compareTo(BigDecimal.ZERO) > 0) {
            account.setBalance(nvl(account.getBalance()).add(recharge));
        }
        if (creditLimit != null && creditLimit.compareTo(BigDecimal.ZERO) >= 0) {
            account.setCreditLimit(creditLimit);
        }
        if (payArrears.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal arrears = nvl(account.getArrearsAmount());
            BigDecimal actual = payArrears.min(arrears);
            // 按时间顺序核销欠费流水，保证明细和汇总一致
            LambdaQueryWrapper<WhArrears> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhArrears::getTenantId, tenantId)
                    .eq(WhArrears::getStatus, "UNPAID")
                    .eq(WhArrears::getDeleteFlag, 0)
                    .orderByAsc(WhArrears::getCreateTime);
            BigDecimal remain = actual;
            for (WhArrears item : whArrearsMapper.selectList(wrapper)) {
                if (remain.compareTo(BigDecimal.ZERO) <= 0) {
                    break;
                }
                BigDecimal itemAmount = nvl(item.getAmount()).subtract(nvl(item.getPaidAmount()));
                BigDecimal use = remain.min(itemAmount);
                item.setPaidAmount(nvl(item.getPaidAmount()).add(use));
                if (nvl(item.getPaidAmount()).compareTo(nvl(item.getAmount())) >= 0) {
                    item.setStatus("PAID");
                }
                item.setUpdateTime(new Date());
                whArrearsMapper.updateById(item);
                remain = remain.subtract(use);
            }
            account.setArrearsAmount(arrears.subtract(actual));
        }
        // 欠费回到信用额度内即恢复正常；否则保持停用（只限制新外呼）
        BigDecimal arrearsNow = nvl(account.getArrearsAmount());
        BigDecimal creditNow = nvl(account.getCreditLimit());
        if (arrearsNow.compareTo(BigDecimal.ZERO) <= 0) {
            account.setArrearsSince(null);
            account.setStatus(1);
        } else if (arrearsNow.compareTo(creditNow) <= 0) {
            account.setStatus(1);
        } else {
            account.setStatus(2);
        }
        account.setUpdateTime(new Date());
        whTenantAccountMapper.updateById(account);
        // 欠费已结清：首次欠费时间需要显式置空（updateById 会忽略 null 字段）
        if (arrearsNow.compareTo(BigDecimal.ZERO) <= 0) {
            com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<WhTenantAccount> clearWrapper =
                    new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<>();
            clearWrapper.eq(WhTenantAccount::getId, account.getId())
                    .set(WhTenantAccount::getArrearsSince, null);
            whTenantAccountMapper.update(null, clearWrapper);
        }
        return BaseResult.ofSuccess(account);
    }

    @PostMapping("/arrears/page")
    @ApiOperation("欠费流水分页")
    public BaseResult<Page<WhArrears>> arrearsPage(@RequestBody Map<String, Object> params) {
        Page<WhArrears> page = new Page<>(pageNum(params), pageSize(params));
        LambdaQueryWrapper<WhArrears> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhArrears::getDeleteFlag, 0);
        if (hasText(params.get("tenantId"))) {
            wrapper.eq(WhArrears::getTenantId, toLong(params.get("tenantId")));
        }
        if (hasText(params.get("status"))) {
            wrapper.eq(WhArrears::getStatus, params.get("status"));
        }
        if (hasText(params.get("period"))) {
            wrapper.eq(WhArrears::getPeriod, params.get("period"));
        }
        wrapper.orderByDesc(WhArrears::getId);
        return BaseResult.ofSuccess(whArrearsMapper.selectPage(page, wrapper));
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
