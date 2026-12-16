package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.dao.mapper.WhArrearsMapper;
import com.huake.erp.wh.dao.mapper.WhBillingInvoiceMapper;
import com.huake.erp.wh.dao.mapper.WhBillingRuleMapper;
import com.huake.erp.wh.dao.mapper.WhBillingUsageMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAppMapper;
import com.huake.erp.wh.dao.mapper.WhTenantAccountMapper;
import com.huake.erp.wh.entity.WhArrears;
import com.huake.erp.wh.entity.WhBillingInvoice;
import com.huake.erp.wh.entity.WhBillingRule;
import com.huake.erp.wh.entity.WhBillingUsage;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhPhoneAuth;
import com.huake.erp.wh.entity.WhPlatformApp;
import com.huake.erp.wh.entity.WhTenantAccount;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * 外呼平台计费服务：规则解析、通话用量落账、月度账单生成与支付。
 *
 * <p>计费模式：</p>
 * <ul>
 *     <li>{@code MINUTE}：按分钟计费，不足一分钟按一分钟，可配置单次最低消费与每月赠送分钟；</li>
 *     <li>{@code SEAT}：按坐席数包月计费，通话不额外收费；</li>
 *     <li>{@code MONTHLY}：整租户包月，通话不额外收费；</li>
 *     <li>{@code MINUTE_SEAT}：分钟费 + 坐席费；</li>
 * </ul>
 *
 * @author mcf
 * @since 2026-11-20
 */
@Service
@Slf4j
public class WhBillingService {

    private static final String MODE_MINUTE = "MINUTE";

    private static final String MODE_SEAT = "SEAT";

    private static final String MODE_MONTHLY = "MONTHLY";

    private static final String MODE_MINUTE_SEAT = "MINUTE_SEAT";

    @Resource
    private WhBillingRuleMapper whBillingRuleMapper;

    @Resource
    private WhBillingUsageMapper whBillingUsageMapper;

    @Resource
    private WhBillingInvoiceMapper whBillingInvoiceMapper;

    @Resource
    private WhPhoneAuthMapper whPhoneAuthMapper;

    @Resource
    private WhPlatformAppMapper whPlatformAppMapper;

    @Resource
    private WhTenantAccountMapper whTenantAccountMapper;

    @Resource
    private WhArrearsMapper whArrearsMapper;

    /**
     * 解析生效的计费规则：组织级优先，其次租户级；同层级按 priority 降序取第一条。
     *
     * @param tenantId 租户
     * @param orgId 组织，可为空
     * @return 规则，未配置返回 null
     */
    public WhBillingRule resolveRule(Long tenantId, Long orgId) {
        if (tenantId == null || tenantId <= 0) {
            return null;
        }
        Date now = new Date();
        if (orgId != null && orgId > 0) {
            WhBillingRule orgRule = selectEffectiveRule(tenantId, orgId, now);
            if (orgRule != null) {
                return orgRule;
            }
        }
        return selectEffectiveRule(tenantId, 0L, now);
    }

    /**
     * 通话用量落账（兼容入口，按通话记录当前状态判定是否计费）。
     *
     * @param record 通话记录
     * @param durationSec 通话时长（秒）
     * @param tenantId 租户
     * @param orgId 组织
     * @return 本条用量的金额
     */
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal charge(WhCallRecord record, int durationSec, Long tenantId, Long orgId) {
        return settle(record, record == null ? null : record.getStatus(), durationSec, tenantId, orgId);
    }

    /**
     * 结算通话用量：只有 {@code CONNECTED} 才计费，按最终时长重算并补差。
     *
     * <p>同一通话只落一条用量（唯一键 call_record_id + delete_flag）。后到的回调如果带来更长时长，
     * 会按同一条规则重新计算金额并只对差额补记，避免出现「时长改了金额没改」或重复计费。</p>
     *
     * @param record 通话记录
     * @param finalStatus 合并后的最终状态
     * @param durationSec 最终通话时长（秒）
     * @param tenantId 租户
     * @param orgId 组织
     * @return 本条用量的最终金额
     */
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal settle(WhCallRecord record, String finalStatus, int durationSec, Long tenantId, Long orgId) {
        if (record == null || record.getId() == null || tenantId == null) {
            return BigDecimal.ZERO;
        }
        boolean billable = "CONNECTED".equals(finalStatus);
        int safeDuration = Math.max(durationSec, 0);
        WhBillingRule rule = resolveRule(tenantId, orgId);
        BigDecimal unitPrice = rule == null ? new BigDecimal("0.15") : nvl(rule.getUnitPrice());
        String billingMode = rule == null ? MODE_MINUTE : modalOrDefault(rule.getBillingMode());
        int billableMinutes = !billable || safeDuration <= 0 ? 0 : (safeDuration + 59) / 60;
        BigDecimal amount = calculateAmount(rule, billingMode, unitPrice, billableMinutes);

        LambdaQueryWrapper<WhBillingUsage> existWrapper = new LambdaQueryWrapper<>();
        existWrapper.eq(WhBillingUsage::getCallRecordId, record.getId())
                .eq(WhBillingUsage::getDeleteFlag, 0)
                .last("limit 1");
        WhBillingUsage exist = whBillingUsageMapper.selectOne(existWrapper);
        boolean created = false;
        if (exist == null) {
            WhBillingUsage usage = buildUsage(record, billableMinutes, billingMode, unitPrice, rule, amount,
                    safeDuration, tenantId, orgId);
            try {
                whBillingUsageMapper.insert(usage);
                exist = usage;
                created = true;
            } catch (DuplicateKeyException e) {
                // 并发回调/补账已落用量，重新读取后按差额补记，绝不把已有金额覆盖成 0
                exist = whBillingUsageMapper.selectOne(existWrapper);
                if (exist == null) {
                    log.warn("用量唯一键冲突但读取不到已有记录，保留通话原费用：callRecordId={}", record.getId());
                    return nvl(record.getFee());
                }
            }
        }
        BigDecimal previousAmount = created ? BigDecimal.ZERO : nvl(exist.getAmount());
        BigDecimal delta = amount.subtract(previousAmount);
        if (!created && (delta.compareTo(BigDecimal.ZERO) != 0
                || !equalsInt(exist.getDurationSec(), safeDuration)
                || !equalsInt(exist.getBillableMinutes(), billableMinutes))) {
            UpdateWrapper<WhBillingUsage> update = new UpdateWrapper<>();
            update.eq("id", exist.getId())
                    .set("duration_sec", safeDuration)
                    .set("billable_minutes", billableMinutes)
                    .set("billing_mode", billingMode)
                    .set("unit_price", unitPrice)
                    .set("seat_price", rule == null ? BigDecimal.ZERO : nvl(rule.getSeatPrice()))
                    .set("amount", amount)
                    .set("update_time", new Date());
            whBillingUsageMapper.update(null, update);
        }

        updatePhoneAuthMonthFee(record, created, previousAmount, amount, tenantId);
        // 资金结算只处理正向金额；金额下调只回写用量，不做退款，避免把已核销余额打乱
        if (delta.compareTo(BigDecimal.ZERO) > 0) {
            try {
                settleFunds(record, tenantId, orgId, delta, exist.getPeriod());
            } catch (Exception e) {
                log.warn("话费结算失败但不影响通话，callRecordId={} amount={} err={}", record.getId(), delta, e.getMessage());
            }
        } else if (delta.compareTo(BigDecimal.ZERO) < 0) {
            log.info("通话用量金额下调，不退还已结算资金：callRecordId={} old={} new={}",
                    record.getId(), previousAmount, amount);
        }
        return amount;
    }

    private WhBillingUsage buildUsage(WhCallRecord record, int billableMinutes, String billingMode,
                                      BigDecimal unitPrice, WhBillingRule rule, BigDecimal amount,
                                      int durationSec, Long tenantId, Long orgId) {
        WhBillingUsage usage = new WhBillingUsage();
        usage.setTenantId(tenantId);
        usage.setOrgId(orgId == null ? 0L : orgId);
        usage.setRuleId(rule == null ? null : rule.getId());
        usage.setCallRecordId(record.getId());
        usage.setCallNo(record.getCallNo());
        usage.setCallerUserId(record.getCallerUserId());
        usage.setCallerUserName(record.getCallerUserName());
        usage.setDurationSec(durationSec);
        usage.setBillableMinutes(billableMinutes);
        usage.setBillingMode(billingMode);
        usage.setUnitPrice(unitPrice);
        usage.setSeatPrice(rule == null ? BigDecimal.ZERO : nvl(rule.getSeatPrice()));
        usage.setAmount(amount);
        usage.setUsageDate(new Date());
        usage.setPeriod(periodOf(new Date()));
        usage.setCreateTime(new Date());
        usage.setDeleteFlag(0);
        return usage;
    }

    private BigDecimal calculateAmount(WhBillingRule rule, String billingMode, BigDecimal unitPrice, int billableMinutes) {
        if (MODE_SEAT.equals(billingMode) || MODE_MONTHLY.equals(billingMode)) {
            // 坐席/包月模式：通话不单独收费，费用在月度账单中按坐席或包月计
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal amount = new BigDecimal(billableMinutes).multiply(unitPrice);
        if (rule != null && rule.getMinCharge() != null && amount.compareTo(BigDecimal.ZERO) > 0
                && amount.compareTo(rule.getMinCharge()) < 0) {
            amount = rule.getMinCharge();
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 同步授权表本月话费：使用原子 SQL 累加，避免并发回调整行覆盖导致丢费。
     */
    private void updatePhoneAuthMonthFee(WhCallRecord record, boolean created,
                                         BigDecimal previousAmount, BigDecimal amount, Long tenantId) {
        if (record.getCallerUserId() == null || tenantId == null) {
            return;
        }
        BigDecimal delta = amount.subtract(previousAmount);
        if (created && amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        if (!created && delta.compareTo(BigDecimal.ZERO) == 0) {
            return;
        }
        int countDelta = amount.compareTo(BigDecimal.ZERO) > 0 && previousAmount.compareTo(BigDecimal.ZERO) <= 0 ? 1 : 0;
        int updated = whPhoneAuthMapper.addMonthUsage(tenantId, record.getCallerUserId(), delta, countDelta);
        if (updated == 0) {
            log.debug("授权表不存在或已删除，跳过月话费同步：tenantId={} userId={}", tenantId, record.getCallerUserId());
        }
    }

    private boolean equalsInt(Integer left, int right) {
        return left != null && left == right;
    }

    /**
     * 结算一条通话的费用：先扣可用余额，不足部分记欠费流水。
     * <p>
     * 设计要点（用户诉求：通话中余额不足不能断线）：
     * 1. 只有结算这一刻处理资金，通话建立与保持过程不做任何余额判断；
     * 2. 余额扣完不再扣，剩余金额全额记入欠费，通话继续；
     * 3. 欠费超过信用额度只把账户标记为「欠费停用」，作用范围仅限「发起新外呼」，
     * 已在通话中的不会被中断。
     */
    private void settleFunds(WhCallRecord record, Long tenantId, Long orgId, BigDecimal amount, String period) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        // 行锁 + 原子增量：同一租户的并发结算串行执行，且余额/欠费只做加减，不整行覆盖
        WhTenantAccount account = lockOrCreateAccount(tenantId);
        if (account == null) {
            return;
        }
        BigDecimal balance = nvl(account.getBalance());
        BigDecimal fromBalance = balance.min(amount);
        BigDecimal shortfall = amount.subtract(fromBalance);
        // 状态基于加锁读到的旧欠费计算，避免 MySQL 从左到右赋值导致额度提前触发
        BigDecimal nextArrears = nvl(account.getArrearsAmount()).add(shortfall);
        BigDecimal creditLimit = nvl(account.getCreditLimit());
        int currentStatus = account.getStatus() == null ? 1 : account.getStatus();
        boolean overLimit = shortfall.compareTo(BigDecimal.ZERO) > 0
                && creditLimit.compareTo(BigDecimal.ZERO) > 0
                && nextArrears.compareTo(creditLimit) > 0;
        int nextStatus = overLimit ? 2 : currentStatus;
        whTenantAccountMapper.applySettlement(account.getId(), fromBalance, shortfall, nextStatus);

        if (shortfall.compareTo(BigDecimal.ZERO) > 0) {
            WhArrears item = new WhArrears();
            item.setTenantId(tenantId);
            item.setTenantName(account.getTenantName());
            item.setOrgId(orgId == null ? 0L : orgId);
            item.setCallRecordId(record.getId());
            item.setCallNo(record.getCallNo());
            item.setCallerUserId(record.getCallerUserId());
            item.setCallerUserName(record.getCallerUserName());
            item.setPeriod(period == null ? periodOf(new Date()) : period);
            item.setAmount(shortfall);
            item.setPaidAmount(BigDecimal.ZERO);
            item.setStatus("UNPAID");
            item.setSource("CALL");
            item.setRemark(amount.compareTo(shortfall) == 0 ? "余额不足，整笔欠费" : "余额不足，差额欠费");
            item.setCreateTime(new Date());
            item.setDeleteFlag(0);
            whArrearsMapper.insert(item);
        }
    }

    /**
     * 加锁读取账户；不存在时创建，创建冲突则重新加锁读取
     */
    private WhTenantAccount lockOrCreateAccount(Long tenantId) {
        if (tenantId == null || tenantId <= 0) {
            return null;
        }
        WhTenantAccount account = whTenantAccountMapper.selectByTenantForUpdate(tenantId);
        if (account != null) {
            return account;
        }
        WhTenantAccount created = new WhTenantAccount();
        created.setTenantId(tenantId);
        created.setBalance(BigDecimal.ZERO);
        created.setCreditLimit(BigDecimal.ZERO);
        created.setArrearsAmount(BigDecimal.ZERO);
        created.setStatus(1);
        created.setCreateTime(new Date());
        created.setDeleteFlag(0);
        try {
            whTenantAccountMapper.insert(created);
            return created;
        } catch (DuplicateKeyException e) {
            // 并发首单结算同时建账户，唯一键保证只有一条，重新加锁读取即可
            return whTenantAccountMapper.selectByTenantForUpdate(tenantId);
        }
    }

    /**
     * 取租户资金账户，没有就按 0 余额、0 信用额度建一个（保持向后兼容，不影响存量租户正常外呼）
     */
    public WhTenantAccount findOrCreateAccount(Long tenantId) {
        if (tenantId == null || tenantId <= 0) {
            return null;
        }
        LambdaQueryWrapper<WhTenantAccount> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhTenantAccount::getTenantId, tenantId)
                .eq(WhTenantAccount::getDeleteFlag, 0)
                .last("limit 1");
        WhTenantAccount account = whTenantAccountMapper.selectOne(wrapper);
        if (account != null) {
            return account;
        }
        account = new WhTenantAccount();
        account.setTenantId(tenantId);
        account.setBalance(BigDecimal.ZERO);
        account.setCreditLimit(BigDecimal.ZERO);
        account.setArrearsAmount(BigDecimal.ZERO);
        account.setStatus(1);
        account.setCreateTime(new Date());
        account.setDeleteFlag(0);
        whTenantAccountMapper.insert(account);
        return account;
    }

    /**
     * 发起外呼前的资金校验：欠费超过信用额度时拒绝新外呼。
     * <p>
     * 只在「拨号入口」调用，通话过程中不会被调用，因此不会造成中途断线。
     *
     * @return 允许外呼返回 null，否则返回拒绝原因
     */
    public String checkDialable(Long tenantId) {
        if (tenantId == null || tenantId <= 0) {
            return null;
        }
        LambdaQueryWrapper<WhTenantAccount> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhTenantAccount::getTenantId, tenantId)
                .eq(WhTenantAccount::getDeleteFlag, 0)
                .last("limit 1");
        WhTenantAccount account = whTenantAccountMapper.selectOne(wrapper);
        if (account == null) {
            // 未开户的租户不拦截，避免升级后存量租户全部无法外呼
            return null;
        }
        BigDecimal arrears = nvl(account.getArrearsAmount());
        BigDecimal credit = nvl(account.getCreditLimit());
        // 未设置信用额度（=0）视为不限制新外呼：升级后存量租户余额都是 0，
        // 若一有欠费就停机会造成业务中断，是否收紧由运营显式设置额度决定
        if (credit.compareTo(BigDecimal.ZERO) > 0 && arrears.compareTo(credit) > 0) {
            return "账户已欠费 " + arrears.setScale(2, RoundingMode.HALF_UP).toPlainString()
                    + " 元（可用透支额度 " + credit.setScale(2, RoundingMode.HALF_UP).toPlainString()
                    + " 元），请充值后再发起外呼";
        }
        return null;
    }

    /**
     * 生成（或重算）某租户/组织某账期的账单。
     *
     * @param tenantId 租户
     * @param orgId 组织，0 表示租户级
     * @param period 账期 yyyy-MM
     * @param orgName 组织名称
     * @return 账单
     */
    @Transactional(rollbackFor = Exception.class)
    public WhBillingInvoice generateInvoice(Long tenantId, Long orgId, String period, String orgName) {
        Long effectiveOrgId = orgId == null ? 0L : orgId;
        WhBillingRule rule = resolveRule(tenantId, effectiveOrgId);

        LambdaQueryWrapper<WhBillingUsage> usageWrapper = new LambdaQueryWrapper<>();
        usageWrapper.eq(WhBillingUsage::getTenantId, tenantId)
                // 租户级出账（orgId=0）汇总该租户全部组织用量；组织级出账只汇总本组织
                .eq(effectiveOrgId > 0, WhBillingUsage::getOrgId, effectiveOrgId)
                .eq(WhBillingUsage::getPeriod, period)
                .eq(WhBillingUsage::getDeleteFlag, 0);
        List<WhBillingUsage> usages = whBillingUsageMapper.selectList(usageWrapper);

        int totalCalls = usages.size();
        int totalMinutes = 0;
        BigDecimal minuteAmount = BigDecimal.ZERO;
        for (WhBillingUsage usage : usages) {
            totalMinutes += usage.getBillableMinutes() == null ? 0 : usage.getBillableMinutes();
            minuteAmount = minuteAmount.add(nvl(usage.getAmount()));
        }

        String billingMode = rule == null ? MODE_MINUTE : modalOrDefault(rule.getBillingMode());
        BigDecimal unitPrice = rule == null ? new BigDecimal("0.15") : nvl(rule.getUnitPrice());
        int freeMinutes = rule == null || rule.getFreeMinutes() == null ? 0 : rule.getFreeMinutes();
        int deductMinutes = Math.min(freeMinutes, totalMinutes);
        if (deductMinutes > 0) {
            BigDecimal deduct = new BigDecimal(deductMinutes).multiply(unitPrice);
            minuteAmount = minuteAmount.subtract(deduct);
            if (minuteAmount.compareTo(BigDecimal.ZERO) < 0) {
                minuteAmount = BigDecimal.ZERO;
            }
        }

        int seatCount = countSeats(tenantId, effectiveOrgId);
        BigDecimal seatAmount = BigDecimal.ZERO;
        BigDecimal monthlyAmount = BigDecimal.ZERO;
        if (MODE_SEAT.equals(billingMode) || MODE_MINUTE_SEAT.equals(billingMode)) {
            seatAmount = new BigDecimal(seatCount).multiply(nvl(rule.getSeatPrice()));
        }
        if (MODE_MONTHLY.equals(billingMode)) {
            monthlyAmount = nvl(rule.getMonthlyFee());
            minuteAmount = BigDecimal.ZERO;
        }
        if (MODE_SEAT.equals(billingMode)) {
            minuteAmount = BigDecimal.ZERO;
        }

        BigDecimal totalAmount = minuteAmount.add(seatAmount).add(monthlyAmount).setScale(2, RoundingMode.HALF_UP);

        LambdaQueryWrapper<WhBillingInvoice> existWrapper = new LambdaQueryWrapper<>();
        existWrapper.eq(WhBillingInvoice::getTenantId, tenantId)
                .eq(WhBillingInvoice::getOrgId, effectiveOrgId)
                .eq(WhBillingInvoice::getPeriod, period)
                .eq(WhBillingInvoice::getDeleteFlag, 0)
                .last("limit 1");
        WhBillingInvoice invoice = whBillingInvoiceMapper.selectOne(existWrapper);
        if (invoice != null && "PAID".equals(invoice.getStatus())) {
            throw new IllegalStateException("该账期账单已支付，无法重算");
        }
        boolean insert = invoice == null;
        if (insert) {
            invoice = new WhBillingInvoice();
            invoice.setTenantId(tenantId);
            invoice.setOrgId(effectiveOrgId);
            invoice.setPeriod(period);
            invoice.setCreateTime(new Date());
            invoice.setDeleteFlag(0);
        }
        invoice.setOrgName(orgName);
        invoice.setTotalCalls(totalCalls);
        invoice.setTotalMinutes(totalMinutes);
        invoice.setSeatCount(seatCount);
        invoice.setMinuteAmount(minuteAmount);
        invoice.setSeatAmount(seatAmount);
        invoice.setMonthlyAmount(monthlyAmount);
        invoice.setTotalAmount(totalAmount);
        invoice.setStatus("UNPAID");
        invoice.setRuleId(rule == null ? null : rule.getId());
        invoice.setRuleSnapshot(ruleSnapshot(rule, billingMode, unitPrice, seatCount));
        invoice.setUpdateTime(new Date());
        if (insert) {
            whBillingInvoiceMapper.insert(invoice);
        } else {
            whBillingInvoiceMapper.updateById(invoice);
        }
        return invoice;
    }

    /**
     * 账单收款。
     *
     * @param invoiceId 账单 id
     * @return 是否成功
     */
    public boolean payInvoice(Long invoiceId) {
        WhBillingInvoice invoice = whBillingInvoiceMapper.selectById(invoiceId);
        if (invoice == null) {
            return false;
        }
        invoice.setStatus("PAID");
        invoice.setPaidTime(new Date());
        invoice.setUpdateTime(new Date());
        whBillingInvoiceMapper.updateById(invoice);
        return true;
    }

    /**
     * 用当前规则为一批历史通话补落用量（用于升级后补账，幂等）。
     *
     * @param tenantId 租户
     * @param orgId 组织
     * @param records 通话记录
     * @return 补账条数
     */
    @Transactional(rollbackFor = Exception.class)
    public int backfillUsage(Long tenantId, Long orgId, List<WhCallRecord> records) {
        if (records == null || records.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (WhCallRecord record : records) {
            LambdaQueryWrapper<WhBillingUsage> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhBillingUsage::getCallRecordId, record.getId())
                    .eq(WhBillingUsage::getDeleteFlag, 0)
                    .last("limit 1");
            if (whBillingUsageMapper.selectOne(wrapper) != null) {
                continue;
            }
            charge(record, record.getDurationSec() == null ? 0 : record.getDurationSec(), tenantId, orgId);
            count++;
        }
        return count;
    }

    private WhBillingRule selectEffectiveRule(Long tenantId, Long orgId, Date now) {
        LambdaQueryWrapper<WhBillingRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhBillingRule::getTenantId, tenantId)
                .eq(WhBillingRule::getOrgId, orgId)
                .eq(WhBillingRule::getStatus, 1)
                .eq(WhBillingRule::getDeleteFlag, 0)
                .orderByDesc(WhBillingRule::getPriority)
                .orderByDesc(WhBillingRule::getId);
        List<WhBillingRule> rules = whBillingRuleMapper.selectList(wrapper);
        for (WhBillingRule rule : rules) {
            if (rule.getEffectiveFrom() != null && rule.getEffectiveFrom().after(startOfDay(now))) {
                continue;
            }
            if (rule.getEffectiveTo() != null && rule.getEffectiveTo().before(startOfDay(now))) {
                continue;
            }
            return rule;
        }
        return null;
    }

    /**
     * 坐席数口径：优先取该租户/组织外呼应用的已用坐席；没有应用时回退到已授权坐席数。
     */
    private int countSeats(Long tenantId, Long orgId) {
        LambdaQueryWrapper<WhPlatformApp> appWrapper = new LambdaQueryWrapper<>();
        appWrapper.eq(WhPlatformApp::getTenantId, tenantId)
                // 组织级账单只算本组织应用；租户级账单汇总该租户全部应用
                .eq(orgId != null && orgId > 0, WhPlatformApp::getOrgId, orgId)
                .eq(WhPlatformApp::getDeleteFlag, 0);
        List<WhPlatformApp> apps = whPlatformAppMapper.selectList(appWrapper);
        int seatUsed = 0;
        for (WhPlatformApp app : apps) {
            seatUsed += app.getSeatUsed() == null ? 0 : app.getSeatUsed();
        }
        if (seatUsed > 0) {
            return seatUsed;
        }
        // 回退到授权坐席数：平台方可能为其它租户出账，需临时忽略租户过滤
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        try {
            TenantIgnoreContext.setIgnore(true);
            LambdaQueryWrapper<WhPhoneAuth> authWrapper = new LambdaQueryWrapper<>();
            authWrapper.eq(WhPhoneAuth::getTenantId, tenantId)
                    .eq(WhPhoneAuth::getAuthStatus, 1)
                    .eq(WhPhoneAuth::getDeleteFlag, 0);
            return whPhoneAuthMapper.selectList(authWrapper).size();
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }
    }

    private String ruleSnapshot(WhBillingRule rule, String billingMode, BigDecimal unitPrice, int seatCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"ruleId\":").append(rule == null ? "null" : rule.getId())
                .append(",\"ruleName\":\"").append(rule == null ? "默认按分钟计费" : safe(rule.getRuleName())).append("\"")
                .append(",\"billingMode\":\"").append(billingMode).append("\"")
                .append(",\"unitPrice\":").append(unitPrice)
                .append(",\"seatPrice\":").append(rule == null ? BigDecimal.ZERO : nvl(rule.getSeatPrice()))
                .append(",\"monthlyFee\":").append(rule == null ? BigDecimal.ZERO : nvl(rule.getMonthlyFee()))
                .append(",\"freeMinutes\":").append(rule == null || rule.getFreeMinutes() == null ? 0 : rule.getFreeMinutes())
                .append(",\"seatCount\":").append(seatCount)
                .append("}");
        return sb.toString();
    }

    private String safe(String value) {
        return value == null ? "" : value.replace("\"", "'");
    }

    private String modalOrDefault(String mode) {
        if (mode == null) {
            return MODE_MINUTE;
        }
        String upper = mode.trim().toUpperCase();
        if (MODE_SEAT.equals(upper) || MODE_MONTHLY.equals(upper) || MODE_MINUTE_SEAT.equals(upper)) {
            return upper;
        }
        return MODE_MINUTE;
    }

    private String periodOf(Date date) {
        return new SimpleDateFormat("yyyy-MM").format(date);
    }

    private Date startOfDay(Date date) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime();
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
