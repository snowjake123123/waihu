package com.huake.erp.wh.service;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.dao.mapper.WhAccountFlowMapper;
import com.huake.erp.wh.dao.mapper.WhArrearsMapper;
import com.huake.erp.wh.dao.mapper.WhBillingInvoiceMapper;
import com.huake.erp.wh.dao.mapper.WhBillingUsageMapper;
import com.huake.erp.wh.dao.mapper.WhInvoiceApplyMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhReconcileResultMapper;
import com.huake.erp.wh.dao.mapper.WhTenantAccountMapper;
import com.huake.erp.wh.entity.WhArrears;
import com.huake.erp.wh.entity.WhBillingInvoice;
import com.huake.erp.wh.entity.WhBillingRule;
import com.huake.erp.wh.entity.WhBillingUsage;
import com.huake.erp.wh.entity.WhOperationAudit;
import com.huake.erp.wh.entity.WhReconcileResult;
import com.huake.erp.wh.entity.WhTenantAccount;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.support.WhDataScopeService;
import com.huake.erp.wh.support.WhDataScopeDeniedException;
import com.huake.erp.wh.vo.resp.WhBillDetailRespVo;
import com.huake.erp.wh.vo.resp.WhBillRespVo;
import com.huake.erp.wh.vo.resp.WhPlatformBillDetailRespVo;
import com.huake.erp.wh.vo.resp.WhPlatformBillRespVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 账单服务（v2 口径）：出账勾稽、期初/充值/消费/调整/期末、成本毛利、对账。
 *
 * <p>账单生成强校验：用量合计与账单金额不一致时拒绝出账并列出差异通话；
 * 成本与毛利只出现在平台端 DTO，企业端 DTO 从编译期隔离。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Service
@Slf4j
public class WhBillService {

    /** 勾稽容差：分位以内视为平账 */
    private static final BigDecimal TOLERANCE = new BigDecimal("0.01");

    @Resource
    private WhBillingService whBillingService;

    @Resource
    private WhBillingInvoiceMapper whBillingInvoiceMapper;

    @Resource
    private WhBillingUsageMapper whBillingUsageMapper;

    @Resource
    private WhAccountFlowMapper whAccountFlowMapper;

    @Resource
    private WhTenantAccountMapper whTenantAccountMapper;

    @Resource
    private WhArrearsMapper whArrearsMapper;

    @Resource
    private WhInvoiceApplyMapper whInvoiceApplyMapper;

    @Resource
    private WhReconcileResultMapper whReconcileResultMapper;

    @Resource
    private WhOperationAuditMapper whOperationAuditMapper;

    @Resource
    private WhInvoiceApplyService whInvoiceApplyService;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    @Resource
    private WhDataScopeService whDataScopeService;

    // ==================================================================
    // 查询（企业端 / 平台端 DTO 隔离）
    // ==================================================================

    /**
     * 企业端账单分页：不含成本与毛利。
     */
    public Map<String, Object> tenantPage(Long tenantId, Map<String, Object> body) {
        Map<String, Object> params = body == null ? new LinkedHashMap<>() : body;
        int pageNum = intOf(params.get("pageNum"), 1);
        int pageSize = Math.min(intOf(params.get("pageSize"), 20), 200);
        LambdaQueryWrapper<WhBillingInvoice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhBillingInvoice::getTenantId, tenantId)
                .eq(WhBillingInvoice::getDeleteFlag, 0);
        // 数据权限：DEPT 只看本组织账单，SELF 无账单维度数据（fail-close 空列表）
        whDataScopeService.applyInvoiceScope(wrapper);
        if (StringUtils.hasText(str(params.get("period")))) {
            wrapper.eq(WhBillingInvoice::getPeriod, str(params.get("period")));
        }
        if (StringUtils.hasText(str(params.get("status")))) {
            wrapper.eq(WhBillingInvoice::getStatus, str(params.get("status")));
        }
        wrapper.orderByDesc(WhBillingInvoice::getPeriod);
        Page<WhBillingInvoice> page = whBillingInvoiceMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<WhBillRespVo> rows = new ArrayList<>(page.getRecords().size());
        for (WhBillingInvoice invoice : page.getRecords()) {
            WhBillRespVo vo = new WhBillRespVo();
            BeanUtils.copyProperties(invoice, vo);
            rows.add(vo);
        }
        Map<String, Object> result = new LinkedHashMap<>(3);
        result.put("total", page.getTotal());
        result.put("list", rows);
        // SELF 范围没有账单可见性，可开票金额一并收敛，避免间接泄露租户金额
        result.put("invoiceableAmount", "SELF".equals(whDataScopeService.scope())
                ? BigDecimal.ZERO : whInvoiceApplyService.invoiceableAmount(tenantId, null));
        return result;
    }

    /**
     * 企业端账单详情：不含成本与毛利。
     */
    public WhBillDetailRespVo tenantDetail(Long invoiceId, Long tenantId) {
        WhBillingInvoice invoice = whBillingInvoiceMapper.selectById(invoiceId);
        if (invoice == null) {
            throw new WhDataScopeDeniedException(404, "账单不存在");
        }
        if (tenantId != null && !tenantId.equals(invoice.getTenantId())) {
            throw new WhDataScopeDeniedException(404, "账单不存在");
        }
        if (!whDataScopeService.canViewInvoice(invoice)) {
            // 越权按不存在处理，不暴露其它组织的账单
            throw new WhDataScopeDeniedException(404, "账单不存在或无权查看");
        }
        WhBillDetailRespVo vo = new WhBillDetailRespVo();
        BeanUtils.copyProperties(invoice, vo);
        fillItems(invoice, vo);
        vo.setInvoiceableAmount(whInvoiceApplyService.invoiceableAmount(invoice.getTenantId(), invoice.getPeriod()));
        return vo;
    }

    /**
     * 平台端账单分页：含成本与毛利。
     */
    public Map<String, Object> platformPage(Map<String, Object> body) {
        Map<String, Object> params = body == null ? new LinkedHashMap<>() : body;
        int pageNum = intOf(params.get("pageNum"), 1);
        int pageSize = Math.min(intOf(params.get("pageSize"), 20), 200);
        LambdaQueryWrapper<WhBillingInvoice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhBillingInvoice::getDeleteFlag, 0);
        if (params.get("tenantId") != null) {
            wrapper.eq(WhBillingInvoice::getTenantId, toLong(params.get("tenantId")));
        }
        if (StringUtils.hasText(str(params.get("period")))) {
            wrapper.eq(WhBillingInvoice::getPeriod, str(params.get("period")));
        }
        if (StringUtils.hasText(str(params.get("status")))) {
            wrapper.eq(WhBillingInvoice::getStatus, str(params.get("status")));
        }
        wrapper.orderByDesc(WhBillingInvoice::getPeriod);
        Page<WhBillingInvoice> page = whBillingInvoiceMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<WhPlatformBillRespVo> rows = new ArrayList<>(page.getRecords().size());
        for (WhBillingInvoice invoice : page.getRecords()) {
            WhPlatformBillRespVo vo = new WhPlatformBillRespVo();
            BeanUtils.copyProperties(invoice, vo);
            rows.add(vo);
        }
        Map<String, Object> result = new LinkedHashMap<>(2);
        result.put("total", page.getTotal());
        result.put("list", rows);
        return result;
    }

    /**
     * 平台端账单详情：含成本与毛利。
     */
    public WhPlatformBillDetailRespVo platformDetail(Long invoiceId) {
        WhBillingInvoice invoice = whBillingInvoiceMapper.selectById(invoiceId);
        if (invoice == null) {
            throw new IllegalStateException("账单不存在");
        }
        WhPlatformBillDetailRespVo vo = new WhPlatformBillDetailRespVo();
        BeanUtils.copyProperties(invoice, vo);
        fillItems(invoice, vo);
        return vo;
    }

    private void fillItems(WhBillingInvoice invoice, WhBillDetailRespVo vo) {
        List<Map<String, Object>> items = new ArrayList<>();
        items.add(item("MINUTE", "通话费 " + nvlInt(invoice.getTotalMinutes()) + " 分钟", invoice.getMinuteAmount()));
        if (nvl(invoice.getSeatAmount()).compareTo(BigDecimal.ZERO) != 0) {
            items.add(item("SEAT", "坐席费 " + nvlInt(invoice.getSeatCount()) + " 个", invoice.getSeatAmount()));
        }
        if (nvl(invoice.getMonthlyAmount()).compareTo(BigDecimal.ZERO) != 0) {
            items.add(item("MONTHLY", "包月费", invoice.getMonthlyAmount()));
        }
        if (nvl(invoice.getAdjustAmount()).compareTo(BigDecimal.ZERO) != 0) {
            items.add(item("ADJUST", "本期调整（补计/冲抵）", invoice.getAdjustAmount()));
        }
        vo.setItems(items);
        vo.setUsageAmount(nvl(whBillingUsageMapper.sumAmountByPeriod(invoice.getTenantId(), invoice.getPeriod())));
    }

    private Map<String, Object> item(String type, String desc, BigDecimal amount) {
        Map<String, Object> item = new LinkedHashMap<>(3);
        item.put("type", type);
        item.put("desc", desc);
        item.put("amount", scale2(amount));
        return item;
    }

    // ==================================================================
    // 出账
    // ==================================================================

    /**
     * 生成账单（含勾稽校验）。勾稽不平直接抛异常，事务回滚不生成账单。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> generate(Long tenantId, Long orgId, String period, boolean dryRun,
                                        String orgName, Long operatorId, String operatorName) {
        if (tenantId == null) {
            throw new IllegalArgumentException("缺少租户信息");
        }
        String targetPeriod = StringUtils.hasText(period) ? period : new SimpleDateFormat("yyyy-MM").format(new Date());
        Long effectiveOrgId = orgId == null ? 0L : orgId;
        List<WhBillingUsage> usages = listUsages(tenantId, effectiveOrgId, targetPeriod);
        BigDecimal usageAmount = BigDecimal.ZERO;
        for (WhBillingUsage usage : usages) {
            usageAmount = usageAmount.add(nvl(usage.getAmount()));
        }
        usageAmount = scale2(usageAmount);
        if (dryRun) {
            Map<String, Object> preview = new LinkedHashMap<>();
            preview.put("tenantId", String.valueOf(tenantId));
            preview.put("period", targetPeriod);
            preview.put("usageCount", usages.size());
            preview.put("usageAmount", usageAmount);
            preview.put("dryRun", true);
            preview.put("message", "试算仅展示用量汇总，未生成账单");
            return preview;
        }
        boolean v2 = "true".equalsIgnoreCase(whPlatformResolver.config("billing.invoice.v2", "true"));
        WhBillingInvoice invoice = whBillingService.generateInvoice(tenantId, effectiveOrgId, targetPeriod, orgName);
        if (v2) {
            verifyReconcile(invoice, usages, usageAmount);
            enrich(invoice, targetPeriod, effectiveOrgId);
            whBillingInvoiceMapper.updateById(invoice);
        }
        writeAudit("BILL_GENERATE", invoice.getId(),
                "生成账单 " + invoice.getBillNo() + "，账期 " + targetPeriod + "，金额 " + invoice.getTotalAmount(),
                operatorId, operatorName);
        return billSummary(invoice);
    }

    /**
     * 重算草稿账单（已支付拒绝）。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> recalculate(Long invoiceId, Long operatorId, String operatorName) {
        WhBillingInvoice invoice = whBillingInvoiceMapper.selectById(invoiceId);
        if (invoice == null) {
            throw new IllegalStateException("账单不存在");
        }
        if ("PAID".equals(invoice.getStatus())) {
            throw new IllegalStateException("账单已支付，不能重算");
        }
        if ("VOID".equals(invoice.getStatus())) {
            throw new IllegalStateException("账单已作废，不能重算");
        }
        return generate(invoice.getTenantId(), invoice.getOrgId(), invoice.getPeriod(), false,
                invoice.getOrgName(), operatorId, operatorName);
    }

    /**
     * 作废账单（不物理删除）。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> voidBill(Long invoiceId, Long operatorId, String operatorName) {
        WhBillingInvoice invoice = whBillingInvoiceMapper.selectById(invoiceId);
        if (invoice == null) {
            throw new IllegalStateException("账单不存在");
        }
        if ("PAID".equals(invoice.getStatus())) {
            throw new IllegalStateException("已支付账单不能作废，请走调整单");
        }
        if ("VOID".equals(invoice.getStatus())) {
            Map<String, Object> result = new LinkedHashMap<>(2);
            result.put("billNo", invoice.getBillNo());
            result.put("status", "VOID");
            return result;
        }
        invoice.setStatus("VOID");
        invoice.setRemark("账单作废");
        invoice.setUpdateTime(new Date());
        whBillingInvoiceMapper.updateById(invoice);
        writeAudit("BILL_VOID", invoice.getId(), "作废账单 " + invoice.getBillNo(), operatorId, operatorName);
        Map<String, Object> result = new LinkedHashMap<>(2);
        result.put("billNo", invoice.getBillNo());
        result.put("status", invoice.getStatus());
        return result;
    }

    private List<WhBillingUsage> listUsages(Long tenantId, Long orgId, String period) {
        LambdaQueryWrapper<WhBillingUsage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhBillingUsage::getTenantId, tenantId)
                .eq(orgId != null && orgId > 0, WhBillingUsage::getOrgId, orgId)
                .eq(WhBillingUsage::getPeriod, period)
                .eq(WhBillingUsage::getDeleteFlag, 0);
        List<WhBillingUsage> usages = whBillingUsageMapper.selectList(wrapper);
        return usages == null ? new ArrayList<>() : usages;
    }

    /**
     * 勾稽：账单金额必须等于用量与坐席/包月费的可解释合计，否则拒绝出账。
     */
    private void verifyReconcile(WhBillingInvoice invoice, List<WhBillingUsage> usages, BigDecimal usageAmount) {
        WhBillingRule rule = whBillingService.resolveRule(invoice.getTenantId(), invoice.getOrgId());
        String mode = rule == null || rule.getBillingMode() == null ? "MINUTE" : rule.getBillingMode();
        BigDecimal unitPrice = rule == null ? new BigDecimal("0.15") : nvl(rule.getUnitPrice());
        int freeMinutes = rule == null || rule.getFreeMinutes() == null ? 0 : rule.getFreeMinutes();
        int totalMinutes = nvlInt(invoice.getTotalMinutes());
        BigDecimal freeDeduct = new BigDecimal(Math.min(freeMinutes, totalMinutes)).multiply(unitPrice);
        BigDecimal expectedMinute;
        if ("SEAT".equals(mode) || "MONTHLY".equals(mode)) {
            expectedMinute = BigDecimal.ZERO;
        } else {
            expectedMinute = usageAmount.subtract(freeDeduct).max(BigDecimal.ZERO);
        }
        BigDecimal expectedTotal = expectedMinute
                .add(nvl(invoice.getSeatAmount()))
                .add(nvl(invoice.getMonthlyAmount()));
        BigDecimal actualMinute = nvl(invoice.getMinuteAmount());
        BigDecimal actualTotal = nvl(invoice.getTotalAmount());
        if (actualMinute.subtract(expectedMinute).abs().compareTo(TOLERANCE) > 0
                || actualTotal.subtract(expectedTotal).abs().compareTo(TOLERANCE) > 0) {
            StringBuilder detail = new StringBuilder();
            int limit = Math.min(usages.size(), 5);
            for (int i = 0; i < limit; i++) {
                if (i > 0) {
                    detail.append("、");
                }
                detail.append(usages.get(i).getCallNo());
            }
            throw new IllegalStateException("账单勾稽不平，拒绝出账：用量合计 " + usageAmount
                    + "，账单通话费 " + actualMinute + "，账单总额 " + actualTotal
                    + "，差异通话 " + usages.size() + " 条（示例：" + detail + "）");
        }
    }

    /**
     * 补齐期初/充值/调整/期末/已开票/应付日/成本毛利/账单号。
     */
    private void enrich(WhBillingInvoice invoice, String period, Long orgId) {
        YearMonth yearMonth = YearMonth.parse(period);
        LocalDate start = yearMonth.atDay(1);
        LocalDate end = yearMonth.atEndOfMonth();
        invoice.setPeriodStart(toDate(start));
        invoice.setPeriodEnd(toDate(end));
        invoice.setBillNo(StringUtils.hasText(invoice.getBillNo())
                ? invoice.getBillNo() : "BL" + period.replace("-", "") + invoice.getId());

        BigDecimal startBalance = previousPeriodEndBalance(invoice.getTenantId(), orgId, period);
        if (startBalance == null) {
            Date startTime = toDate(start);
            startBalance = nvl(whAccountFlowMapper.balanceBefore(invoice.getTenantId(), startTime));
        }
        BigDecimal recharge = nvl(whAccountFlowMapper.sumRecharge(invoice.getTenantId(), period));
        BigDecimal adjust = nvl(whAccountFlowMapper.sumAdjust(invoice.getTenantId(), period));
        BigDecimal total = nvl(invoice.getTotalAmount());
        BigDecimal consume = scale2(total.add(adjust));
        BigDecimal endBalance = scale2(startBalance.add(recharge).subtract(consume));

        invoice.setPeriodStartBalance(scale2(startBalance));
        invoice.setRechargeAmount(scale2(recharge));
        invoice.setAdjustAmount(scale2(adjust));
        invoice.setConsumeAmount(consume);
        invoice.setPeriodEndBalance(endBalance);
        invoice.setInvoiceAmount(scale2(nvl(whInvoiceApplyMapper.sumIssued(invoice.getTenantId(), period))));
        invoice.setTotalLineCost(scale2(nvl(invoice.getTotalLineCost())));
        invoice.setGrossProfit(scale2(total.subtract(nvl(invoice.getTotalLineCost()))));
        int dueDays = intOf(whPlatformResolver.config("billing.invoice.due-days", "15"), 15);
        invoice.setDueDate(toDate(end.plusDays(dueDays)));
        Date periodEndTime = endOfDay(end);
        invoice.setLateUsageCount(whBillingUsageMapper.countLateUsage(invoice.getTenantId(), period, periodEndTime));
        invoice.setUpdateTime(new Date());
    }

    private BigDecimal previousPeriodEndBalance(Long tenantId, Long orgId, String period) {
        YearMonth current = YearMonth.parse(period);
        String previous = current.minusMonths(1).toString();
        LambdaQueryWrapper<WhBillingInvoice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhBillingInvoice::getTenantId, tenantId)
                .eq(WhBillingInvoice::getOrgId, orgId == null ? 0L : orgId)
                .eq(WhBillingInvoice::getPeriod, previous)
                .eq(WhBillingInvoice::getDeleteFlag, 0)
                .last("limit 1");
        WhBillingInvoice previousInvoice = whBillingInvoiceMapper.selectOne(wrapper);
        return previousInvoice == null ? null : previousInvoice.getPeriodEndBalance();
    }

    private Map<String, Object> billSummary(WhBillingInvoice invoice) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(invoice.getId()));
        result.put("billNo", invoice.getBillNo());
        result.put("period", invoice.getPeriod());
        result.put("totalAmount", invoice.getTotalAmount());
        result.put("consumeAmount", invoice.getConsumeAmount());
        result.put("rechargeAmount", invoice.getRechargeAmount());
        result.put("adjustAmount", invoice.getAdjustAmount());
        result.put("periodStartBalance", invoice.getPeriodStartBalance());
        result.put("periodEndBalance", invoice.getPeriodEndBalance());
        result.put("invoiceAmount", invoice.getInvoiceAmount());
        result.put("status", invoice.getStatus());
        return result;
    }

    // ==================================================================
    // 对账
    // ==================================================================

    /**
     * 触发对账：按账期对四表做勾稽，结果落 wh_reconcile_result。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> reconcile(String period, Date date, Long operatorId, String operatorName) {
        String targetPeriod = StringUtils.hasText(period)
                ? period : new SimpleDateFormat("yyyy-MM").format(new Date());
        List<Long> tenantIds = listUsageTenants(targetPeriod);
        String reconcileNo = "RC" + new SimpleDateFormat("yyyyMMddHHmmss").format(new Date())
                + String.format("%03d", (int) (Math.random() * 1000));
        List<Map<String, Object>> usageBillDiffs = new ArrayList<>();
        List<Map<String, Object>> billAccountDiffs = new ArrayList<>();
        List<Map<String, Object>> costProfitDiffs = new ArrayList<>();
        List<Map<String, Object>> arrearsDiffs = new ArrayList<>();
        BigDecimal threshold = new BigDecimal(whPlatformResolver.config("billing.reconcile.diff-threshold", "0.01"));

        for (Long tenantId : tenantIds) {
            WhBillingInvoice invoice = findInvoice(tenantId, targetPeriod);
            BigDecimal usageAmount = nvl(whBillingUsageMapper.sumAmountByPeriod(tenantId, targetPeriod));
            BigDecimal lineCost = nvl(whBillingUsageMapper.sumLineCostByPeriod(tenantId, targetPeriod));
            WhTenantAccount account = findAccount(tenantId);
            BigDecimal balance = account == null ? BigDecimal.ZERO : nvl(account.getBalance());
            BigDecimal arrears = account == null ? BigDecimal.ZERO : nvl(account.getArrearsAmount());
            BigDecimal flowNet = nvl(whAccountFlowMapper.sumNet(tenantId));

            // 维度 1：消费 vs 账单
            if (invoice == null) {
                if (usageAmount.compareTo(BigDecimal.ZERO) != 0) {
                    usageBillDiffs.add(diff(tenantId, "缺少账单", usageAmount, BigDecimal.ZERO, usageAmount));
                }
            } else {
                BigDecimal expected = nvl(invoice.getMinuteAmount()).add(nvl(invoice.getSeatAmount()))
                        .add(nvl(invoice.getMonthlyAmount()));
                BigDecimal diff = nvl(invoice.getTotalAmount()).subtract(expected);
                if (diff.abs().compareTo(threshold) > 0) {
                    usageBillDiffs.add(diff(tenantId, "账单金额与费用项不平", expected, invoice.getTotalAmount(), diff));
                }
            }

            // 维度 2：账单 vs 账户
            if (invoice != null) {
                BigDecimal expectedEnd = nvl(invoice.getPeriodStartBalance())
                        .add(nvl(invoice.getRechargeAmount()))
                        .subtract(nvl(invoice.getConsumeAmount()));
                BigDecimal diff = nvl(invoice.getPeriodEndBalance()).subtract(expectedEnd);
                if (diff.abs().compareTo(threshold) > 0) {
                    billAccountDiffs.add(diff(tenantId, "期初+充值-消费≠期末", expectedEnd, invoice.getPeriodEndBalance(), diff));
                }
            }
            BigDecimal flowDiff = flowNet.subtract(balance);
            if (flowDiff.abs().compareTo(threshold) > 0) {
                billAccountDiffs.add(diff(tenantId, "流水净额≠账户余额", flowNet, balance, flowDiff));
            }

            // 维度 3：客户费-线路成本 vs 毛利
            if (invoice != null) {
                BigDecimal expectedProfit = nvl(invoice.getTotalAmount()).subtract(lineCost);
                BigDecimal diff = nvl(invoice.getGrossProfit()).subtract(expectedProfit);
                if (diff.abs().compareTo(threshold) > 0) {
                    costProfitDiffs.add(diff(tenantId, "毛利与成本不平", expectedProfit, invoice.getGrossProfit(), diff));
                }
            }

            // 维度 4：欠费 vs 账户
            BigDecimal arrearsOutstanding = sumArrearsOutstanding(tenantId);
            BigDecimal arrearsDiff = arrearsOutstanding.subtract(arrears);
            if (arrearsDiff.abs().compareTo(threshold) > 0) {
                arrearsDiffs.add(diff(tenantId, "欠费明细≠账户欠费", arrearsOutstanding, arrears, arrearsDiff));
            }
        }

        saveReconcile(reconcileNo, targetPeriod, date, "USAGE_BILL", tenantIds.size(), usageBillDiffs, operatorId);
        saveReconcile(reconcileNo, targetPeriod, date, "BILL_ACCOUNT", tenantIds.size(), billAccountDiffs, operatorId);
        saveReconcile(reconcileNo, targetPeriod, date, "COST_PROFIT", tenantIds.size(), costProfitDiffs, operatorId);
        saveReconcile(reconcileNo, targetPeriod, date, "ARREARS_BILL", tenantIds.size(), arrearsDiffs, operatorId);

        int diffCount = usageBillDiffs.size() + billAccountDiffs.size()
                + costProfitDiffs.size() + arrearsDiffs.size();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("reconcileNo", reconcileNo);
        result.put("period", targetPeriod);
        result.put("tenants", tenantIds.size());
        result.put("diffCount", diffCount);
        result.put("status", diffCount == 0 ? "PASS" : "PARTIAL");
        result.put("details", resultDetails(usageBillDiffs, billAccountDiffs, costProfitDiffs, arrearsDiffs));
        writeAudit("RECONCILE_RUN", null,
                "触发对账 " + reconcileNo + "，账期 " + targetPeriod + "，差异 " + diffCount + " 笔",
                operatorId, operatorName);
        return result;
    }

    /**
     * 对账结果分页。
     */
    public Map<String, Object> reconcilePage(Map<String, Object> body) {
        Map<String, Object> params = body == null ? new LinkedHashMap<>() : body;
        int pageNum = intOf(params.get("pageNum"), 1);
        int pageSize = Math.min(intOf(params.get("pageSize"), 20), 200);
        LambdaQueryWrapper<WhReconcileResult> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(str(params.get("period")))) {
            wrapper.eq(WhReconcileResult::getPeriod, str(params.get("period")));
        }
        if (StringUtils.hasText(str(params.get("dimension")))) {
            wrapper.eq(WhReconcileResult::getDimension, str(params.get("dimension")));
        }
        if (StringUtils.hasText(str(params.get("status")))) {
            wrapper.eq(WhReconcileResult::getStatus, str(params.get("status")));
        }
        wrapper.orderByDesc(WhReconcileResult::getCreateTime);
        Page<WhReconcileResult> page = whReconcileResultMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Map<String, Object> result = new LinkedHashMap<>(2);
        result.put("total", page.getTotal());
        result.put("list", page.getRecords());
        return result;
    }

    /**
     * 对账差异明细。
     */
    public WhReconcileResult reconcileDetail(Long id) {
        return whReconcileResultMapper.selectById(id);
    }

    private void saveReconcile(String reconcileNo, String period, Date date, String dimension,
                               int tenants, List<Map<String, Object>> diffs, Long operatorId) {
        BigDecimal diffAmount = BigDecimal.ZERO;
        for (Map<String, Object> diff : diffs) {
            diffAmount = diffAmount.add(nvl((BigDecimal) diff.get("diffAmount")));
        }
        WhReconcileResult result = new WhReconcileResult();
        result.setId(IdWorker.getId());
        result.setReconcileNo(reconcileNo);
        result.setPeriod(period);
        result.setReconcileDate(date == null ? new Date() : date);
        result.setDimension(dimension);
        result.setTenants(tenants);
        result.setDiffCount(diffs.size());
        result.setDiffAmount(scale2(diffAmount));
        result.setStatus(diffs.isEmpty() ? "PASS" : "PARTIAL");
        result.setDetailJson(JSON.toJSONString(diffs));
        result.setCreateBy(operatorId);
        result.setCreateTime(new Date());
        result.setTenantId(0L);
        whReconcileResultMapper.insert(result);
    }

    private Map<String, Object> resultDetails(List<Map<String, Object>> usageBillDiffs,
                                              List<Map<String, Object>> billAccountDiffs,
                                              List<Map<String, Object>> costProfitDiffs,
                                              List<Map<String, Object>> arrearsDiffs) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("USAGE_BILL", usageBillDiffs);
        details.put("BILL_ACCOUNT", billAccountDiffs);
        details.put("COST_PROFIT", costProfitDiffs);
        details.put("ARREARS_BILL", arrearsDiffs);
        return details;
    }

    private Map<String, Object> diff(Long tenantId, String reason, BigDecimal expected,
                                     BigDecimal actual, BigDecimal diffAmount) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("tenantId", String.valueOf(tenantId));
        item.put("reason", reason);
        item.put("expected", scale2(expected));
        item.put("actual", scale2(actual));
        item.put("diffAmount", scale2(diffAmount));
        return item;
    }

    private List<Long> listUsageTenants(String period) {
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        TenantIgnoreContext.setIgnore(true);
        try {
            LambdaQueryWrapper<WhBillingUsage> wrapper = new LambdaQueryWrapper<>();
            wrapper.select(WhBillingUsage::getTenantId)
                    .eq(WhBillingUsage::getPeriod, period)
                    .eq(WhBillingUsage::getDeleteFlag, 0)
                    .groupBy(WhBillingUsage::getTenantId);
            List<WhBillingUsage> rows = whBillingUsageMapper.selectList(wrapper);
            List<Long> tenantIds = new ArrayList<>();
            for (WhBillingUsage row : rows) {
                if (row.getTenantId() != null && !tenantIds.contains(row.getTenantId())) {
                    tenantIds.add(row.getTenantId());
                }
            }
            return tenantIds;
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }
    }

    private WhBillingInvoice findInvoice(Long tenantId, String period) {
        LambdaQueryWrapper<WhBillingInvoice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhBillingInvoice::getTenantId, tenantId)
                .eq(WhBillingInvoice::getPeriod, period)
                .eq(WhBillingInvoice::getDeleteFlag, 0)
                .orderByDesc(WhBillingInvoice::getId)
                .last("limit 1");
        return whBillingInvoiceMapper.selectOne(wrapper);
    }

    private WhTenantAccount findAccount(Long tenantId) {
        LambdaQueryWrapper<WhTenantAccount> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhTenantAccount::getTenantId, tenantId)
                .eq(WhTenantAccount::getDeleteFlag, 0)
                .last("limit 1");
        return whTenantAccountMapper.selectOne(wrapper);
    }

    private BigDecimal sumArrearsOutstanding(Long tenantId) {
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        TenantIgnoreContext.setIgnore(true);
        try {
            LambdaQueryWrapper<WhArrears> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhArrears::getTenantId, tenantId).eq(WhArrears::getDeleteFlag, 0);
            List<WhArrears> rows = whArrearsMapper.selectList(wrapper);
            BigDecimal total = BigDecimal.ZERO;
            for (WhArrears item : rows) {
                total = total.add(nvl(item.getAmount()).subtract(nvl(item.getPaidAmount())));
            }
            return total;
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }
    }

    private void writeAudit(String bizType, Long bizId, String detail, Long operatorId, String operatorName) {
        try {
            WhOperationAudit audit = new WhOperationAudit();
            audit.setBizType(bizType);
            audit.setBizId(bizId);
            audit.setOperatorId(operatorId);
            audit.setOperatorName(operatorName);
            audit.setActionDetail(detail);
            audit.setOperateTime(new Date());
            whOperationAuditMapper.insert(audit);
        } catch (Exception e) {
            log.warn("账单审计落库失败：{}", e.getMessage());
        }
    }

    private Date toDate(LocalDate localDate) {
        return Date.from(localDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private Date endOfDay(LocalDate localDate) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(toDate(localDate));
        calendar.set(Calendar.HOUR_OF_DAY, 23);
        calendar.set(Calendar.MINUTE, 59);
        calendar.set(Calendar.SECOND, 59);
        return calendar.getTime();
    }

    private BigDecimal scale2(BigDecimal value) {
        return nvl(value).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private int nvlInt(Integer value) {
        return value == null ? 0 : value;
    }

    private String str(Object value) {
        return value == null ? null : value.toString().trim();
    }

    private Long toLong(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private int intOf(Object value, int defaultValue) {
        if (value == null || value.toString().trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
