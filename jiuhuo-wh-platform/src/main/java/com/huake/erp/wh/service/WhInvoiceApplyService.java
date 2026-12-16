package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.wh.dao.mapper.WhBillingInvoiceMapper;
import com.huake.erp.wh.dao.mapper.WhInvoiceApplyMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhRechargeMapper;
import com.huake.erp.wh.entity.WhBillingInvoice;
import com.huake.erp.wh.entity.WhInvoiceApply;
import com.huake.erp.wh.entity.WhOperationAudit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 开票申请服务：提交、撤销、审核、登记开票。
 *
 * <p>校验：申请金额不超过可开票金额（已支付账单 − 已开票 − 在途），赠送金额不可开票，
 * 专票必填开户行等字段，同一账单不可重复申请。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Service
@Slf4j
public class WhInvoiceApplyService {

    private static final String STATUS_APPLIED = "APPLIED";

    private static final String STATUS_APPROVED = "APPROVED";

    private static final String STATUS_ISSUED = "ISSUED";

    private static final String STATUS_REJECTED = "REJECTED";

    private static final String STATUS_CANCELLED = "CANCELLED";

    @Resource
    private WhInvoiceApplyMapper whInvoiceApplyMapper;

    @Resource
    private WhBillingInvoiceMapper whBillingInvoiceMapper;

    @Resource
    private WhRechargeMapper whRechargeMapper;

    @Resource
    private WhOperationAuditMapper whOperationAuditMapper;

    /**
     * 计算租户当前可开票金额。
     */
    public BigDecimal invoiceableAmount(Long tenantId, String period) {
        BigDecimal paidBills = period == null
                ? nvl(whBillingInvoiceMapper.sumPaidAmount(tenantId))
                : nvl(whBillingInvoiceMapper.sumPaidAmountByPeriod(tenantId, period));
        // 赠送金额不可开票：以已到账充值本金为上限
        BigDecimal paidRecharge = nvl(whRechargeMapper.sumPaidPrincipal(tenantId));
        BigDecimal upper = paidBills.min(paidRecharge);
        BigDecimal issued = nvl(whInvoiceApplyMapper.sumIssuedAll(tenantId));
        BigDecimal inFlight = nvl(whInvoiceApplyMapper.sumInFlight(tenantId));
        BigDecimal invoiceable = upper.subtract(issued).subtract(inFlight);
        return invoiceable.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : scale2(invoiceable);
    }

    /**
     * 提交开票申请。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> apply(Long tenantId, Map<String, Object> body, Long operatorId, String operatorName) {
        if (tenantId == null) {
            throw new IllegalArgumentException("缺少租户信息");
        }
        if (body == null) {
            throw new IllegalArgumentException("开票信息不能为空");
        }
        String invoiceType = defaultString(body.get("invoiceType"), "ELECTRONIC");
        String titleType = defaultString(body.get("titleType"), "COMPANY");
        String title = str(body.get("title"));
        if (!StringUtils.hasText(title)) {
            throw new IllegalArgumentException("发票抬头不能为空");
        }
        if ("SPECIAL".equals(invoiceType)) {
            requireField(body, "taxNo", "纳税人识别号");
            requireField(body, "bankName", "开户行");
            requireField(body, "bankAccount", "银行账号");
            requireField(body, "regAddress", "注册地址");
            requireField(body, "regPhone", "注册电话");
        }
        BigDecimal amount = decimalOf(body.get("amount"));
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("开票金额必须大于 0");
        }
        String period = str(body.get("period"));
        List<Long> billIds = longListOf(body.get("billIds"));
        if (StringUtils.hasText(period) && billIds.isEmpty()) {
            throw new IllegalArgumentException("指定账期开票时必须选择账单");
        }
        if (!billIds.isEmpty()) {
            List<WhBillingInvoice> bills = whBillingInvoiceMapper.selectBatchIds(billIds);
            if (bills.size() != billIds.size()) {
                throw new IllegalArgumentException("部分账单不存在");
            }
            for (WhBillingInvoice bill : bills) {
                if (!tenantId.equals(bill.getTenantId())) {
                    throw new IllegalArgumentException("无权对其它租户账单开票");
                }
                if (!"PAID".equals(bill.getStatus())) {
                    throw new IllegalArgumentException("账单 " + bill.getBillNo() + " 未支付，不能开票");
                }
                if (StringUtils.hasText(period) && !period.equals(bill.getPeriod())) {
                    throw new IllegalArgumentException("账单 " + bill.getBillNo() + " 不属于账期 " + period);
                }
            }
            checkDuplicateBill(billIds);
        }

        BigDecimal invoiceable = invoiceableAmount(tenantId, period);
        if (amount.compareTo(invoiceable) > 0) {
            Map<String, Object> error = new LinkedHashMap<>(3);
            error.put("code", 0x4A01);
            error.put("message", "开票金额超出可开票金额");
            error.put("invoiceableAmount", invoiceable);
            return error;
        }

        long id = IdWorker.getId();
        WhInvoiceApply apply = new WhInvoiceApply();
        apply.setId(id);
        apply.setApplyNo("IV" + new SimpleDateFormat("yyyyMMdd").format(new Date()) + id);
        apply.setTenantId(tenantId);
        apply.setTenantName(str(body.get("tenantName")));
        apply.setPeriod(period);
        apply.setBillIds(joinIds(billIds));
        apply.setInvoiceType(invoiceType);
        apply.setTitleType(titleType);
        apply.setTitle(title);
        apply.setTaxNo(str(body.get("taxNo")));
        apply.setBankName(str(body.get("bankName")));
        apply.setBankAccount(str(body.get("bankAccount")));
        apply.setRegAddress(str(body.get("regAddress")));
        apply.setRegPhone(str(body.get("regPhone")));
        apply.setReceiveEmail(str(body.get("receiveEmail")));
        apply.setReceiveName(str(body.get("receiveName")));
        apply.setReceivePhone(str(body.get("receivePhone")));
        apply.setReceiveAddress(str(body.get("receiveAddress")));
        apply.setAmount(scale2(amount));
        apply.setTaxRate(body.get("taxRate") == null ? null : decimalOf(body.get("taxRate")));
        apply.setStatus(STATUS_APPLIED);
        apply.setCreateBy(operatorId);
        apply.setCreateTime(new Date());
        apply.setDeleteFlag(0);
        whInvoiceApplyMapper.insert(apply);
        writeAudit("INVOICE_APPLY", apply.getId(),
                "提交开票申请 " + apply.getApplyNo() + "，金额 " + apply.getAmount() + "，类型 " + invoiceType,
                operatorId, operatorName);

        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("applyNo", apply.getApplyNo());
        result.put("status", apply.getStatus());
        result.put("amount", apply.getAmount());
        return result;
    }

    /**
     * 租户自己的开票记录。
     */
    public Map<String, Object> page(Long tenantId, Map<String, Object> body) {
        Map<String, Object> params = body == null ? new LinkedHashMap<>() : body;
        int pageNum = intOf(params.get("pageNum"), 1);
        int pageSize = Math.min(intOf(params.get("pageSize"), 20), 200);
        LambdaQueryWrapper<WhInvoiceApply> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhInvoiceApply::getDeleteFlag, 0);
        if (tenantId != null) {
            wrapper.eq(WhInvoiceApply::getTenantId, tenantId);
        } else if (params.get("tenantId") != null) {
            wrapper.eq(WhInvoiceApply::getTenantId, toLong(params.get("tenantId")));
        }
        if (StringUtils.hasText(str(params.get("status")))) {
            wrapper.eq(WhInvoiceApply::getStatus, str(params.get("status")));
        }
        if (StringUtils.hasText(str(params.get("period")))) {
            wrapper.eq(WhInvoiceApply::getPeriod, str(params.get("period")));
        }
        if (StringUtils.hasText(str(params.get("keyword")))) {
            String keyword = str(params.get("keyword"));
            wrapper.and(w -> w.like(WhInvoiceApply::getTitle, keyword)
                    .or().like(WhInvoiceApply::getApplyNo, keyword)
                    .or().like(WhInvoiceApply::getInvoiceNo, keyword));
        }
        wrapper.orderByDesc(WhInvoiceApply::getCreateTime);
        Page<WhInvoiceApply> page = whInvoiceApplyMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Map<String, Object> result = new LinkedHashMap<>(3);
        result.put("total", page.getTotal());
        result.put("list", page.getRecords());
        result.put("invoiceableAmount", tenantId == null ? null : invoiceableAmount(tenantId, null));
        return result;
    }

    /**
     * 撤销（仅 APPLIED）。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> cancel(Long id, Long tenantId, Long operatorId, String operatorName) {
        WhInvoiceApply apply = whInvoiceApplyMapper.selectById(id);
        if (apply == null) {
            throw new IllegalStateException("开票申请不存在");
        }
        if (tenantId != null && !tenantId.equals(apply.getTenantId())) {
            throw new IllegalStateException("无权撤销其它租户申请");
        }
        if (!STATUS_APPLIED.equals(apply.getStatus())) {
            throw new IllegalStateException("只有已申请状态可以撤销");
        }
        apply.setStatus(STATUS_CANCELLED);
        apply.setUpdateTime(new Date());
        whInvoiceApplyMapper.updateById(apply);
        writeAudit("INVOICE_CANCEL", apply.getId(), "撤销开票申请 " + apply.getApplyNo(), operatorId, operatorName);
        Map<String, Object> result = new LinkedHashMap<>(2);
        result.put("applyNo", apply.getApplyNo());
        result.put("status", apply.getStatus());
        return result;
    }

    /**
     * 审核通过/驳回。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> audit(Long id, Map<String, Object> body, Long operatorId, String operatorName) {
        WhInvoiceApply apply = whInvoiceApplyMapper.selectById(id);
        if (apply == null) {
            throw new IllegalStateException("开票申请不存在");
        }
        if (!STATUS_APPLIED.equals(apply.getStatus())) {
            throw new IllegalStateException("只有已申请状态可以审核");
        }
        Map<String, Object> params = body == null ? new LinkedHashMap<>() : body;
        boolean approve = params.get("approve") == null || Boolean.parseBoolean(params.get("approve").toString());
        apply.setStatus(approve ? STATUS_APPROVED : STATUS_REJECTED);
        apply.setAuditBy(operatorId);
        apply.setAuditName(operatorName);
        apply.setAuditTime(new Date());
        if (!approve) {
            apply.setRejectReason(str(params.get("rejectReason")));
        }
        apply.setUpdateTime(new Date());
        whInvoiceApplyMapper.updateById(apply);
        writeAudit("INVOICE_AUDIT", apply.getId(),
                (approve ? "审核通过开票申请 " : "驳回开票申请 ") + apply.getApplyNo()
                        + (approve ? "" : "，原因：" + apply.getRejectReason()), operatorId, operatorName);
        Map<String, Object> result = new LinkedHashMap<>(2);
        result.put("applyNo", apply.getApplyNo());
        result.put("status", apply.getStatus());
        return result;
    }

    /**
     * 登记已开票：置 ISSUED，回写关联账单已开票金额。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> issue(Long id, Map<String, Object> body, Long operatorId, String operatorName) {
        WhInvoiceApply apply = whInvoiceApplyMapper.selectById(id);
        if (apply == null) {
            throw new IllegalStateException("开票申请不存在");
        }
        if (STATUS_ISSUED.equals(apply.getStatus())) {
            Map<String, Object> result = new LinkedHashMap<>(2);
            result.put("applyNo", apply.getApplyNo());
            result.put("status", STATUS_ISSUED);
            return result;
        }
        if (!STATUS_APPLIED.equals(apply.getStatus()) && !STATUS_APPROVED.equals(apply.getStatus())) {
            throw new IllegalStateException("当前状态不可登记开票：" + apply.getStatus());
        }
        Map<String, Object> params = body == null ? new LinkedHashMap<>() : body;
        if (!StringUtils.hasText(str(params.get("invoiceNo")))) {
            throw new IllegalArgumentException("发票号码不能为空");
        }
        apply.setInvoiceNo(str(params.get("invoiceNo")));
        apply.setInvoiceCode(str(params.get("invoiceCode")));
        apply.setFileUrl(str(params.get("fileUrl")));
        apply.setExpressNo(str(params.get("expressNo")));
        apply.setIssuedTime(params.get("issuedTime") == null ? new Date() : params.get("issuedTime") instanceof Date
                ? (Date) params.get("issuedTime") : new Date());
        apply.setStatus(STATUS_ISSUED);
        apply.setUpdateTime(new Date());
        whInvoiceApplyMapper.updateById(apply);

        refreshBillInvoiceAmount(apply);
        writeAudit("INVOICE_ISSUE", apply.getId(),
                "登记开票 " + apply.getApplyNo() + "，发票号 " + apply.getInvoiceNo() + "，金额 " + apply.getAmount(),
                operatorId, operatorName);
        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("applyNo", apply.getApplyNo());
        result.put("status", apply.getStatus());
        result.put("invoiceNo", apply.getInvoiceNo());
        return result;
    }

    /**
     * 按账单维度重算已开票金额（一张账单可分次开票）。
     */
    private void refreshBillInvoiceAmount(WhInvoiceApply issued) {
        List<Long> billIds = longListOf(issued.getBillIds());
        if (billIds.isEmpty()) {
            return;
        }
        List<WhInvoiceApply> issuedApplies = whInvoiceApplyMapper.selectList(
                new LambdaQueryWrapper<WhInvoiceApply>()
                        .eq(WhInvoiceApply::getTenantId, issued.getTenantId())
                        .eq(WhInvoiceApply::getStatus, STATUS_ISSUED)
                        .eq(WhInvoiceApply::getDeleteFlag, 0));
        for (Long billId : billIds) {
            BigDecimal total = BigDecimal.ZERO;
            for (WhInvoiceApply apply : issuedApplies) {
                if (longListOf(apply.getBillIds()).contains(billId)) {
                    total = total.add(nvl(apply.getAmount()));
                }
            }
            WhBillingInvoice bill = whBillingInvoiceMapper.selectById(billId);
            if (bill != null) {
                bill.setInvoiceAmount(scale2(total));
                bill.setUpdateTime(new Date());
                whBillingInvoiceMapper.updateById(bill);
            }
        }
    }

    private void checkDuplicateBill(List<Long> billIds) {
        List<WhInvoiceApply> active = whInvoiceApplyMapper.selectList(
                new LambdaQueryWrapper<WhInvoiceApply>()
                        .eq(WhInvoiceApply::getDeleteFlag, 0)
                        .and(w -> w.eq(WhInvoiceApply::getStatus, STATUS_APPLIED)
                                .or().eq(WhInvoiceApply::getStatus, STATUS_APPROVED)
                                .or().eq(WhInvoiceApply::getStatus, STATUS_ISSUED)));
        for (WhInvoiceApply apply : active) {
            List<Long> existing = longListOf(apply.getBillIds());
            for (Long billId : billIds) {
                if (existing.contains(billId)) {
                    throw new IllegalStateException("账单已在申请单 " + apply.getApplyNo() + " 中，不能重复申请");
                }
            }
        }
    }

    private void requireField(Map<String, Object> body, String key, String label) {
        if (!StringUtils.hasText(str(body.get(key)))) {
            throw new IllegalArgumentException(label + "不能为空（专用发票必填）");
        }
    }

    private String joinIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (Long id : ids) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(id);
        }
        return sb.toString();
    }

    private List<Long> longListOf(Object value) {
        List<Long> ids = new ArrayList<>();
        if (value == null) {
            return ids;
        }
        if (value instanceof List) {
            for (Object item : (List<?>) value) {
                Long id = toLong(item);
                if (id != null) {
                    ids.add(id);
                }
            }
            return ids;
        }
        for (String part : value.toString().split(",")) {
            Long id = toLong(part);
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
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
            log.warn("开票审计落库失败：{}", e.getMessage());
        }
    }

    private String defaultString(Object value, String defaultValue) {
        return StringUtils.hasText(str(value)) ? str(value) : defaultValue;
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
