package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.dao.mapper.WhAccountFlowMapper;
import com.huake.erp.wh.dao.mapper.WhArrearsMapper;
import com.huake.erp.wh.dao.mapper.WhBillingInvoiceMapper;
import com.huake.erp.wh.dao.mapper.WhBillingUsageMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhRechargeMapper;
import com.huake.erp.wh.dao.mapper.WhTenantAccountMapper;
import com.huake.erp.wh.entity.WhAccountFlow;
import com.huake.erp.wh.entity.WhArrears;
import com.huake.erp.wh.entity.WhBillingInvoice;
import com.huake.erp.wh.entity.WhOperationAudit;
import com.huake.erp.wh.entity.WhRecharge;
import com.huake.erp.wh.entity.WhTenantAccount;
import com.huake.erp.wh.platform.WhPlatformResolver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 账户资金服务：充值登记/确认到账/撤销/退款、余额与流水、账单余额支付。
 *
 * <p>核心约束：余额只能由 {@code wh_account_flow} 推导，任何余额变更必须同事务写一条流水；
 * 确认到账以 {@code order_no} 幂等，重复调用返回同一结果，不重复上账。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Service
@Slf4j
public class WhAccountService {

    private static final String STATUS_UNPAID = "UNPAID";

    private static final String STATUS_PAID = "PAID";

    private static final String STATUS_FAILED = "FAILED";

    private static final String STATUS_REFUND = "REFUND";

    @Resource
    private WhRechargeMapper whRechargeMapper;

    @Resource
    private WhAccountFlowMapper whAccountFlowMapper;

    @Resource
    private WhTenantAccountMapper whTenantAccountMapper;

    @Resource
    private WhArrearsMapper whArrearsMapper;

    @Resource
    private WhBillingInvoiceMapper whBillingInvoiceMapper;

    @Resource
    private WhBillingUsageMapper whBillingUsageMapper;

    @Resource
    private WhOperationAuditMapper whOperationAuditMapper;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    // ==================================================================
    // 充值
    // ==================================================================

    /**
     * 充值流水分页：平台端可跨租户（tenantId 可选），租户端强制本人租户。
     */
    public Map<String, Object> rechargePage(Long tenantId, Map<String, Object> body) {
        Map<String, Object> params = body == null ? new LinkedHashMap<>() : body;
        int pageNum = intOf(params.get("pageNum"), 1);
        int pageSize = Math.min(intOf(params.get("pageSize"), 20), 200);
        LambdaQueryWrapper<WhRecharge> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhRecharge::getDeleteFlag, 0);
        if (tenantId != null) {
            wrapper.eq(WhRecharge::getTenantId, tenantId);
        } else if (params.get("tenantId") != null) {
            wrapper.eq(WhRecharge::getTenantId, toLong(params.get("tenantId")));
        }
        if (StringUtils.hasText(str(params.get("payStatus")))) {
            wrapper.eq(WhRecharge::getPayStatus, str(params.get("payStatus")));
        }
        if (StringUtils.hasText(str(params.get("channel")))) {
            wrapper.eq(WhRecharge::getChannel, str(params.get("channel")));
        }
        if (params.get("startTime") != null) {
            wrapper.ge(WhRecharge::getCreateTime, params.get("startTime"));
        }
        if (params.get("endTime") != null) {
            wrapper.le(WhRecharge::getCreateTime, params.get("endTime"));
        }
        wrapper.orderByDesc(WhRecharge::getCreateTime);
        Page<WhRecharge> page = whRechargeMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Map<String, Object> result = new LinkedHashMap<>(2);
        result.put("total", page.getTotal());
        result.put("list", page.getRecords());
        return result;
    }

    /**
     * 登记充值（默认 UNPAID，不影响余额）。
     */
    @Transactional(rollbackFor = Exception.class)
    public WhRecharge register(Map<String, Object> body, Long operatorId, String operatorName) {
        if (body == null) {
            throw new IllegalArgumentException("充值信息不能为空");
        }
        Long tenantId = toLong(body.get("tenantId"));
        if (tenantId == null) {
            throw new IllegalArgumentException("请选择充值租户");
        }
        BigDecimal amount = decimalOf(body.get("amount"));
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("充值金额必须大于 0");
        }
        BigDecimal gift = decimalOf(body.get("giftAmount"));
        if (gift.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("赠送金额不能为负数");
        }
        String orderNo = str(body.get("orderNo"));
        if (!StringUtils.hasText(orderNo)) {
            throw new IllegalArgumentException("外部支付单号不能为空（幂等键）");
        }
        WhRecharge exist = whRechargeMapper.selectByOrderNo(orderNo);
        if (exist != null) {
            throw new IllegalStateException("该支付单号已存在充值单 " + exist.getRechargeNo() + "，请勿重复登记");
        }
        long id = IdWorker.getId();
        WhRecharge recharge = new WhRecharge();
        recharge.setId(id);
        recharge.setRechargeNo("RC" + new SimpleDateFormat("yyyyMMdd").format(new Date()) + id);
        recharge.setOrderNo(orderNo);
        recharge.setTenantId(tenantId);
        recharge.setTenantName(str(body.get("tenantName")));
        recharge.setOrgId(toLong(body.get("orgId")) == null ? 0L : toLong(body.get("orgId")));
        recharge.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
        recharge.setGiftAmount(gift.setScale(2, RoundingMode.HALF_UP));
        recharge.setChannel(StringUtils.hasText(str(body.get("channel"))) ? str(body.get("channel")) : "OFFLINE");
        recharge.setPayStatus(STATUS_UNPAID);
        recharge.setVoucherUrl(str(body.get("voucherUrl")));
        recharge.setRemark(str(body.get("remark")));
        recharge.setCreateBy(operatorId);
        recharge.setBalanceBefore(BigDecimal.ZERO);
        recharge.setBalanceAfter(BigDecimal.ZERO);
        recharge.setCreateTime(new Date());
        recharge.setDeleteFlag(0);
        try {
            whRechargeMapper.insert(recharge);
        } catch (DuplicateKeyException e) {
            throw new IllegalStateException("该支付单号已存在充值单，请勿重复登记");
        }
        writeAudit("RECHARGE_REGISTER", recharge.getId(),
                "登记充值 " + recharge.getRechargeNo() + "，金额 " + recharge.getAmount()
                        + "，赠送 " + recharge.getGiftAmount(), operatorId, operatorName);
        return recharge;
    }

    /**
     * 确认到账：锁充值单 → 锁账户 → 上账 → 写流水 → 欠费冲销 → 置 PAID。
     *
     * <p>已 PAID 时直接返回同一结果，不重复上账（幂等）。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> confirm(Long id, Map<String, Object> body, Long operatorId, String operatorName) {
        WhRecharge recharge = whRechargeMapper.selectByIdForUpdate(id);
        if (recharge == null) {
            throw new IllegalStateException("充值单不存在");
        }
        if (STATUS_PAID.equals(recharge.getPayStatus())) {
            return confirmResult(recharge, null, null);
        }
        if (!STATUS_UNPAID.equals(recharge.getPayStatus())) {
            throw new IllegalStateException("当前充值单状态为 " + recharge.getPayStatus() + "，不能确认到账");
        }
        Long tenantId = recharge.getTenantId();
        WhPlatformResolver.bind(tenantId, recharge.getOrgId());
        try {
            WhTenantAccount account = lockOrCreateAccount(tenantId, recharge.getTenantName());
            BigDecimal before = nvl(account.getBalance());
            BigDecimal amount = nvl(recharge.getAmount());
            BigDecimal gift = nvl(recharge.getGiftAmount());
            BigDecimal after = before.add(amount).add(gift);
            Date payTime = parseDate(body == null ? null : body.get("payTime"));
            if (payTime == null) {
                payTime = new Date();
            }
            String period = new SimpleDateFormat("yyyy-MM").format(payTime);
            String transactionNo = body == null ? null : str(body.get("transactionNo"));

            // 两条流水：充值本金与赠送分开，保证可开票金额只含本金
            String rechargeFlowNo = writeFlow(tenantId, recharge.getOrgId(), "RECHARGE", 1, amount,
                    before, before.add(amount), "RECHARGE", recharge.getId(), recharge.getRechargeNo(),
                    period, "充值到账", operatorId);
            String giftFlowNo = null;
            if (gift.compareTo(BigDecimal.ZERO) > 0) {
                giftFlowNo = writeFlow(tenantId, recharge.getOrgId(), "GIFT", 1, gift,
                        before.add(amount), after, "RECHARGE", recharge.getId(), recharge.getRechargeNo(),
                        period, "充值赠送", operatorId);
            }

            account.setBalance(after);
            account.setTotalRecharge(nvl(account.getTotalRecharge()).add(amount).add(gift));
            int tenantStatus = account.getStatus() == null ? 1 : account.getStatus();
            if (tenantStatus == 2 && after.compareTo(BigDecimal.ZERO) >= 0) {
                tenantStatus = 1;
            }
            account.setStatus(tenantStatus);
            BigDecimal arrearsPaid = offsetArrears(account, period, operatorId);
            account.setLastSettleTime(payTime);
            account.setUpdateTime(new Date());
            whTenantAccountMapper.updateById(account);

            recharge.setPayStatus(STATUS_PAID);
            recharge.setPayTime(payTime);
            recharge.setTransactionNo(transactionNo);
            recharge.setBalanceBefore(before);
            recharge.setBalanceAfter(after);
            recharge.setOperatorId(operatorId);
            recharge.setOperatorName(operatorName);
            recharge.setUpdateTime(new Date());
            whRechargeMapper.updateById(recharge);

            writeAudit("RECHARGE_CONFIRM", recharge.getId(),
                    "确认到账 " + recharge.getRechargeNo() + "，" + before + " → " + after
                            + "，冲销欠费 " + arrearsPaid, operatorId, operatorName);
            Map<String, Object> result = confirmResult(recharge, rechargeFlowNo, giftFlowNo);
            result.put("tenantStatus", tenantStatus);
            return result;
        } finally {
            WhPlatformResolver.clear();
        }
    }

    private Map<String, Object> confirmResult(WhRecharge recharge, String flowNo, String giftFlowNo) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rechargeNo", recharge.getRechargeNo());
        result.put("amount", recharge.getAmount());
        result.put("giftAmount", recharge.getGiftAmount());
        result.put("balanceBefore", recharge.getBalanceBefore());
        result.put("balanceAfter", recharge.getBalanceAfter());
        result.put("flowNo", flowNo);
        result.put("giftFlowNo", giftFlowNo);
        result.put("payStatus", recharge.getPayStatus());
        result.put("idempotent", true);
        return result;
    }

    /**
     * 撤销未到账单。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> cancel(Long id, Long operatorId, String operatorName) {
        WhRecharge recharge = whRechargeMapper.selectByIdForUpdate(id);
        if (recharge == null) {
            throw new IllegalStateException("充值单不存在");
        }
        if (!STATUS_UNPAID.equals(recharge.getPayStatus())) {
            throw new IllegalStateException("只有未到账的充值单可以撤销");
        }
        recharge.setPayStatus(STATUS_FAILED);
        recharge.setUpdateTime(new Date());
        whRechargeMapper.updateById(recharge);
        writeAudit("RECHARGE_CANCEL", recharge.getId(), "撤销充值 " + recharge.getRechargeNo(), operatorId, operatorName);
        Map<String, Object> result = new LinkedHashMap<>(2);
        result.put("rechargeNo", recharge.getRechargeNo());
        result.put("payStatus", recharge.getPayStatus());
        return result;
    }

    /**
     * 退款：生成反向流水，校验余额充足；赠送金额不退款。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> refund(Long id, Map<String, Object> body, Long operatorId, String operatorName) {
        WhRecharge recharge = whRechargeMapper.selectByIdForUpdate(id);
        if (recharge == null) {
            throw new IllegalStateException("充值单不存在");
        }
        if (!STATUS_PAID.equals(recharge.getPayStatus())) {
            throw new IllegalStateException("只有已到账的充值单可以退款");
        }
        BigDecimal amount = body != null && body.get("amount") != null
                ? decimalOf(body.get("amount")) : nvl(recharge.getAmount());
        if (amount.compareTo(BigDecimal.ZERO) <= 0 || amount.compareTo(nvl(recharge.getAmount())) > 0) {
            throw new IllegalArgumentException("退款金额必须大于 0 且不超过充值金额");
        }
        Long tenantId = recharge.getTenantId();
        WhPlatformResolver.bind(tenantId, recharge.getOrgId());
        try {
            WhTenantAccount account = lockOrCreateAccount(tenantId, recharge.getTenantName());
            BigDecimal before = nvl(account.getBalance());
            if (before.compareTo(amount) < 0) {
                throw new IllegalStateException("账户余额不足，无法退款（当前余额 " + before + "）");
            }
            BigDecimal after = before.subtract(amount);
            String period = new SimpleDateFormat("yyyy-MM").format(new Date());
            String flowNo = writeFlow(tenantId, recharge.getOrgId(), "REFUND", -1, amount,
                    before, after, "RECHARGE", recharge.getId(), recharge.getRechargeNo(),
                    period, "充值退款", operatorId);
            account.setBalance(after);
            account.setUpdateTime(new Date());
            whTenantAccountMapper.updateById(account);

            recharge.setPayStatus(STATUS_REFUND);
            recharge.setUpdateTime(new Date());
            whRechargeMapper.updateById(recharge);
            writeAudit("RECHARGE_REFUND", recharge.getId(),
                    "充值退款 " + recharge.getRechargeNo() + "，金额 " + amount + "，" + before + " → " + after,
                    operatorId, operatorName);
            Map<String, Object> result = new LinkedHashMap<>(4);
            result.put("rechargeNo", recharge.getRechargeNo());
            result.put("flowNo", flowNo);
            result.put("balanceBefore", before);
            result.put("balanceAfter", after);
            return result;
        } finally {
            WhPlatformResolver.clear();
        }
    }

    /**
     * 按可用余额逐笔冲销欠费，写 ARREARS_PAY 流水，返回冲销金额。
     */
    private BigDecimal offsetArrears(WhTenantAccount account, String period, Long operatorId) {
        BigDecimal available = nvl(account.getBalance());
        if (available.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        TenantIgnoreContext.setIgnore(true);
        try {
            LambdaQueryWrapper<WhArrears> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhArrears::getTenantId, account.getTenantId())
                    .eq(WhArrears::getStatus, STATUS_UNPAID)
                    .eq(WhArrears::getDeleteFlag, 0)
                    .orderByAsc(WhArrears::getCreateTime);
            List<WhArrears> items = whArrearsMapper.selectList(wrapper);
            BigDecimal totalPaid = BigDecimal.ZERO;
            BigDecimal remaining = available;
            for (WhArrears item : items) {
                if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                    break;
                }
                BigDecimal unpaid = nvl(item.getAmount()).subtract(nvl(item.getPaidAmount()));
                if (unpaid.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                BigDecimal pay = remaining.min(unpaid);
                item.setPaidAmount(nvl(item.getPaidAmount()).add(pay));
                item.setStatus(item.getPaidAmount().compareTo(nvl(item.getAmount())) >= 0 ? STATUS_PAID : STATUS_UNPAID);
                item.setUpdateTime(new Date());
                whArrearsMapper.updateById(item);
                BigDecimal before = nvl(account.getBalance()).subtract(totalPaid);
                BigDecimal after = before.subtract(pay);
                writeFlow(account.getTenantId(), item.getOrgId(), "ARREARS_PAY", -1, pay,
                        before, after, "ARREARS", item.getId(), item.getCallNo(), period, "欠费自动补缴", operatorId);
                totalPaid = totalPaid.add(pay);
                remaining = remaining.subtract(pay);
            }
            account.setBalance(nvl(account.getBalance()).subtract(totalPaid));
            account.setArrearsAmount(nvl(account.getArrearsAmount()).subtract(totalPaid).max(BigDecimal.ZERO));
            return totalPaid;
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }
    }

    // ==================================================================
    // 余额与流水
    // ==================================================================

    /**
     * 账户概览：余额/信用/欠费/未出账/本期预测期末。
     */
    public Map<String, Object> accountOverview(Long tenantId) {
        if (tenantId == null) {
            throw new IllegalArgumentException("缺少租户信息");
        }
        WhPlatformResolver.bind(tenantId, 0L);
        try {
            WhTenantAccount account = findAccount(tenantId);
            BigDecimal balance = account == null ? BigDecimal.ZERO : nvl(account.getBalance());
            BigDecimal credit = account == null ? BigDecimal.ZERO : nvl(account.getCreditLimit());
            BigDecimal arrears = account == null ? BigDecimal.ZERO : nvl(account.getArrearsAmount());
            String period = new SimpleDateFormat("yyyy-MM").format(new Date());
            Date periodStart = startOfMonth(new Date());
            BigDecimal startBalance = whAccountFlowMapper.balanceBefore(tenantId, periodStart);
            if (startBalance == null) {
                startBalance = BigDecimal.ZERO;
            }
            BigDecimal periodRecharge = nvl(whAccountFlowMapper.sumRecharge(tenantId, period));
            BigDecimal periodConsume = nvl(whBillingUsageMapper.sumAmountByPeriod(tenantId, period));
            BigDecimal unbilled = periodConsume;

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("tenantId", String.valueOf(tenantId));
            result.put("balance", scale2(balance));
            result.put("creditLimit", scale2(credit));
            result.put("available", scale2(balance.add(credit).subtract(arrears)));
            result.put("arrearsAmount", scale2(arrears));
            result.put("unbilledAmount", scale2(unbilled));
            result.put("status", account == null ? 1 : account.getStatus());
            result.put("statusText", account != null && account.getStatus() != null && account.getStatus() == 2 ? "欠费停用" : "正常");
            result.put("currentPeriod", period);
            result.put("periodStartBalance", scale2(startBalance));
            result.put("periodRecharge", scale2(periodRecharge));
            result.put("periodConsume", scale2(periodConsume));
            // 消费实时从余额扣减，预测期末即当前余额（前端需标注「预测」）
            result.put("estimateEndBalance", scale2(balance));
            result.put("estimateNote", "消费实时结算，预测期末按当前余额展示");
            return result;
        } finally {
            WhPlatformResolver.clear();
        }
    }

    /**
     * 资金流水分页。
     */
    public Map<String, Object> flowPage(Long tenantId, Map<String, Object> body) {
        if (tenantId == null) {
            throw new IllegalArgumentException("缺少租户信息");
        }
        Map<String, Object> params = body == null ? new LinkedHashMap<>() : body;
        int pageNum = intOf(params.get("pageNum"), 1);
        int pageSize = Math.min(intOf(params.get("pageSize"), 20), 200);
        LambdaQueryWrapper<WhAccountFlow> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhAccountFlow::getTenantId, tenantId);
        if (StringUtils.hasText(str(params.get("flowType")))) {
            wrapper.eq(WhAccountFlow::getFlowType, str(params.get("flowType")));
        }
        if (StringUtils.hasText(str(params.get("period")))) {
            wrapper.eq(WhAccountFlow::getPeriod, str(params.get("period")));
        }
        if (params.get("startTime") != null) {
            wrapper.ge(WhAccountFlow::getCreateTime, params.get("startTime"));
        }
        if (params.get("endTime") != null) {
            wrapper.le(WhAccountFlow::getCreateTime, params.get("endTime"));
        }
        wrapper.orderByDesc(WhAccountFlow::getCreateTime);
        Page<WhAccountFlow> page = whAccountFlowMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Map<String, Object> result = new LinkedHashMap<>(2);
        result.put("total", page.getTotal());
        result.put("list", page.getRecords());
        return result;
    }

    /**
     * 余额支付账单。
     *
     * <p>默认只改账单支付状态、不扣余额：通话费在结算时已实时从余额扣减，
     * 出账后再扣一次会重复计费。仅当显式开启 {@code billing.invoice.pay-deduct=true}
     * （例如预付费改后付费模式）时才扣减余额并写 CONSUME 流水。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> payBill(Long invoiceId, Long tenantId, Long operatorId, String operatorName) {
        WhBillingInvoice invoice = whBillingInvoiceMapper.selectById(invoiceId);
        if (invoice == null) {
            throw new IllegalStateException("账单不存在");
        }
        if (tenantId != null && !tenantId.equals(invoice.getTenantId())) {
            throw new IllegalStateException("无权支付其它租户账单");
        }
        if (STATUS_PAID.equals(invoice.getStatus())) {
            Map<String, Object> result = new LinkedHashMap<>(3);
            result.put("billNo", invoice.getBillNo());
            result.put("status", STATUS_PAID);
            result.put("deducted", false);
            return result;
        }
        if ("VOID".equals(invoice.getStatus())) {
            throw new IllegalStateException("账单已作废，不能支付");
        }
        boolean deduct = "true".equalsIgnoreCase(whPlatformResolver.config("billing.invoice.pay-deduct", "false"));
        if (!deduct) {
            invoice.setStatus(STATUS_PAID);
            invoice.setPaidTime(new Date());
            invoice.setUpdateTime(new Date());
            whBillingInvoiceMapper.updateById(invoice);
            writeAudit("INVOICE_PAY", invoice.getId(),
                    "账单确认已付 " + invoice.getBillNo() + "，金额 " + invoice.getTotalAmount()
                            + "（话费已实时结算，不重复扣余额）", operatorId, operatorName);
            Map<String, Object> result = new LinkedHashMap<>(4);
            result.put("billNo", invoice.getBillNo());
            result.put("status", STATUS_PAID);
            result.put("deducted", false);
            return result;
        }
        Long targetTenant = invoice.getTenantId();
        WhPlatformResolver.bind(targetTenant, invoice.getOrgId());
        try {
            WhTenantAccount account = lockOrCreateAccount(targetTenant, invoice.getOrgName());
            BigDecimal amount = nvl(invoice.getTotalAmount());
            BigDecimal before = nvl(account.getBalance());
            if (before.compareTo(amount) < 0) {
                throw new IllegalStateException("账户余额不足，当前余额 " + before + "，应付 " + amount);
            }
            BigDecimal after = before.subtract(amount);
            String flowNo = writeFlow(targetTenant, invoice.getOrgId(), "CONSUME", -1, amount,
                    before, after, "INVOICE", invoice.getId(), invoice.getBillNo(),
                    invoice.getPeriod(), "余额支付账单", operatorId);
            account.setBalance(after);
            account.setTotalConsumed(nvl(account.getTotalConsumed()).add(amount));
            account.setLastSettleTime(new Date());
            account.setUpdateTime(new Date());
            whTenantAccountMapper.updateById(account);

            invoice.setStatus(STATUS_PAID);
            invoice.setPaidTime(new Date());
            invoice.setUpdateTime(new Date());
            whBillingInvoiceMapper.updateById(invoice);

            writeAudit("INVOICE_PAY", invoice.getId(),
                    "余额支付账单 " + invoice.getBillNo() + "，金额 " + amount + "，" + before + " → " + after,
                    operatorId, operatorName);
            Map<String, Object> result = new LinkedHashMap<>(6);
            result.put("billNo", invoice.getBillNo());
            result.put("flowNo", flowNo);
            result.put("balanceBefore", before);
            result.put("balanceAfter", after);
            result.put("status", STATUS_PAID);
            result.put("deducted", true);
            return result;
        } finally {
            WhPlatformResolver.clear();
        }
    }

    // ==================================================================
    // 账户与流水工具
    // ==================================================================

    private WhTenantAccount findAccount(Long tenantId) {
        LambdaQueryWrapper<WhTenantAccount> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhTenantAccount::getTenantId, tenantId)
                .eq(WhTenantAccount::getDeleteFlag, 0)
                .last("limit 1");
        return whTenantAccountMapper.selectOne(wrapper);
    }

    private WhTenantAccount lockOrCreateAccount(Long tenantId, String tenantName) {
        WhTenantAccount account = whTenantAccountMapper.selectByTenantForUpdate(tenantId);
        if (account != null) {
            return account;
        }
        WhTenantAccount created = new WhTenantAccount();
        created.setTenantId(tenantId);
        created.setTenantName(tenantName);
        created.setBalance(BigDecimal.ZERO);
        created.setCreditLimit(BigDecimal.ZERO);
        created.setArrearsAmount(BigDecimal.ZERO);
        created.setTotalRecharge(BigDecimal.ZERO);
        created.setTotalConsumed(BigDecimal.ZERO);
        created.setUnbilledAmount(BigDecimal.ZERO);
        created.setStatus(1);
        created.setCreateTime(new Date());
        created.setDeleteFlag(0);
        try {
            whTenantAccountMapper.insert(created);
            return created;
        } catch (DuplicateKeyException e) {
            WhTenantAccount exist = whTenantAccountMapper.selectByTenantForUpdate(tenantId);
            if (exist == null) {
                throw new IllegalStateException("账户创建失败，请重试");
            }
            return exist;
        }
    }

    private String writeFlow(Long tenantId, Long orgId, String flowType, int direction, BigDecimal amount,
                             BigDecimal before, BigDecimal after, String bizType, Long bizId, String bizNo,
                             String period, String remark, Long operatorId) {
        long id = IdWorker.getId();
        WhAccountFlow flow = new WhAccountFlow();
        flow.setId(id);
        flow.setFlowNo("AF" + new SimpleDateFormat("yyyyMMdd").format(new Date()) + id);
        flow.setTenantId(tenantId);
        flow.setOrgId(orgId == null ? 0L : orgId);
        flow.setFlowType(flowType);
        flow.setDirection(direction);
        // 流水金额与账户余额保持同一精度（4 位），否则 0.075 被记成 0.08，账实不平
        flow.setAmount(scale4(amount));
        flow.setBalanceBefore(scale4(before));
        flow.setBalanceAfter(scale4(after));
        flow.setBizType(bizType);
        flow.setBizId(bizId);
        flow.setBizNo(bizNo);
        flow.setPeriod(period);
        flow.setRemark(remark);
        flow.setOperatorId(operatorId);
        flow.setCreateTime(new Date());
        whAccountFlowMapper.insert(flow);
        return flow.getFlowNo();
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
            log.warn("充值审计落库失败：{}", e.getMessage());
        }
    }

    private Date startOfMonth(Date date) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime();
    }

    private Date parseDate(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        String text = value.toString().trim();
        String[] patterns = {"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd", "yyyy/MM/dd HH:mm:ss"};
        for (String pattern : patterns) {
            try {
                return new SimpleDateFormat(pattern).parse(text);
            } catch (Exception ignored) {
                // 尝试下一个格式
            }
        }
        return null;
    }

    private BigDecimal decimalOf(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(value.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("金额格式不正确：" + value);
        }
    }

    private BigDecimal scale2(BigDecimal value) {
        return nvl(value).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 资金类落库精度：与账户余额、计费金额一致保留 4 位，避免账实差
     */
    private BigDecimal scale4(BigDecimal value) {
        return nvl(value).setScale(4, RoundingMode.HALF_UP);
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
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
