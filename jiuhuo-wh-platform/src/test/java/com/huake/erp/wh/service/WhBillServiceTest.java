package com.huake.erp.wh.service;

import com.huake.erp.wh.dao.mapper.WhAccountFlowMapper;
import com.huake.erp.wh.dao.mapper.WhArrearsMapper;
import com.huake.erp.wh.dao.mapper.WhBillingInvoiceMapper;
import com.huake.erp.wh.dao.mapper.WhBillingUsageMapper;
import com.huake.erp.wh.dao.mapper.WhInvoiceApplyMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhReconcileResultMapper;
import com.huake.erp.wh.dao.mapper.WhTenantAccountMapper;
import com.huake.erp.wh.entity.WhBillingInvoice;
import com.huake.erp.wh.entity.WhBillingRule;
import com.huake.erp.wh.entity.WhBillingUsage;
import com.huake.erp.wh.platform.WhPlatformResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 出账勾稽与期初期末回归测试。
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WhBillServiceTest {

    @Mock
    private WhBillingService whBillingService;
    @Mock
    private WhBillingInvoiceMapper whBillingInvoiceMapper;
    @Mock
    private WhBillingUsageMapper whBillingUsageMapper;
    @Mock
    private WhAccountFlowMapper whAccountFlowMapper;
    @Mock
    private WhTenantAccountMapper whTenantAccountMapper;
    @Mock
    private WhArrearsMapper whArrearsMapper;
    @Mock
    private WhInvoiceApplyMapper whInvoiceApplyMapper;
    @Mock
    private WhReconcileResultMapper whReconcileResultMapper;
    @Mock
    private WhOperationAuditMapper whOperationAuditMapper;
    @Mock
    private WhInvoiceApplyService whInvoiceApplyService;
    @Mock
    private WhPlatformResolver whPlatformResolver;

    @InjectMocks
    private WhBillService whBillService;

    @Test
    @DisplayName("D5：用量与账单金额不平 → 拒绝出账并列出差异常通话")
    void reconcileMismatchRejectsBill() {
        when(whPlatformResolver.config(anyString(), anyString())).thenAnswer(inv -> inv.getArgument(1));
        when(whBillingUsageMapper.selectList(any())).thenReturn(usages(new String[]{"10.00", "5.00"}, "WH-1", "WH-2"));
        WhBillingRule rule = rule("MINUTE", "0.15", 0);
        when(whBillingService.resolveRule(anyLong(), anyLong())).thenReturn(rule);
        WhBillingInvoice invoice = invoice(new BigDecimal("12.00"), new BigDecimal("12.00"), 100);
        when(whBillingService.generateInvoice(anyLong(), anyLong(), anyString(), any())).thenReturn(invoice);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> whBillService.generate(88L, 0L, "2026-12", false, "测试租户", 1L, "运营"));

        assertEquals(true, error.getMessage().contains("勾稽不平"));
        assertEquals(true, error.getMessage().contains("WH-1"));
    }

    @Test
    @DisplayName("D6：勾稽通过时补期初/充值/消费/期末/已开票/应付日/毛利")
    void generateFillsPeriodColumns() {
        when(whPlatformResolver.config(anyString(), anyString())).thenAnswer(inv -> inv.getArgument(1));
        when(whBillingUsageMapper.selectList(any())).thenReturn(usages(new String[]{"10.00"}, "WH-1"));
        when(whBillingService.resolveRule(anyLong(), anyLong())).thenReturn(rule("MINUTE", "0.15", 0));
        WhBillingInvoice invoice = invoice(new BigDecimal("10.00"), new BigDecimal("10.00"), 100);
        invoice.setTotalLineCost(new BigDecimal("4.00"));
        when(whBillingService.generateInvoice(anyLong(), anyLong(), anyString(), any())).thenReturn(invoice);
        when(whBillingInvoiceMapper.selectOne(any())).thenReturn(null);
        when(whAccountFlowMapper.balanceBefore(anyLong(), any(Date.class))).thenReturn(new BigDecimal("100.00"));
        when(whAccountFlowMapper.sumRecharge(anyLong(), anyString())).thenReturn(new BigDecimal("50.00"));
        when(whAccountFlowMapper.sumAdjust(anyLong(), anyString())).thenReturn(BigDecimal.ZERO);
        when(whInvoiceApplyMapper.sumIssued(anyLong(), anyString())).thenReturn(new BigDecimal("20.00"));
        when(whBillingUsageMapper.countLateUsage(anyLong(), anyString(), any(Date.class))).thenReturn(2);
        when(whBillingInvoiceMapper.updateById(any(WhBillingInvoice.class))).thenReturn(1);

        Map<String, Object> result = whBillService.generate(88L, 0L, "2026-12", false, "测试租户", 1L, "运营");

        assertNotNull(result.get("billNo"));
        assertEquals(new BigDecimal("100.00"), invoice.getPeriodStartBalance());
        assertEquals(new BigDecimal("50.00"), invoice.getRechargeAmount());
        assertEquals(new BigDecimal("10.00"), invoice.getConsumeAmount());
        // 期初 100 + 充值 50 - 消费 10 = 期末 140
        assertEquals(new BigDecimal("140.00"), invoice.getPeriodEndBalance());
        assertEquals(new BigDecimal("20.00"), invoice.getInvoiceAmount());
        assertEquals(new BigDecimal("6.00"), invoice.getGrossProfit());
        assertEquals(2, invoice.getLateUsageCount());
        assertNotNull(invoice.getDueDate());
        assertNotNull(invoice.getPeriodStart());
        assertNotNull(invoice.getPeriodEnd());
    }

    @Test
    @DisplayName("dryRun 只试算，不生成账单")
    void dryRunDoesNotPersist() {
        when(whBillingUsageMapper.selectList(any())).thenReturn(usages(new String[]{"10.00", "2.50"}, "WH-1", "WH-2"));

        Map<String, Object> result = whBillService.generate(88L, 0L, "2026-12", true, "测试租户", 1L, "运营");

        assertEquals(true, result.get("dryRun"));
        assertEquals(new BigDecimal("12.50"), result.get("usageAmount"));
        assertEquals(2, result.get("usageCount"));
    }

    @Test
    @DisplayName("已支付账单不能作废")
    void paidBillCannotBeVoided() {
        WhBillingInvoice invoice = invoice(new BigDecimal("10.00"), new BigDecimal("10.00"), 10);
        invoice.setStatus("PAID");
        when(whBillingInvoiceMapper.selectById(1L)).thenReturn(invoice);

        assertThrows(IllegalStateException.class, () -> whBillService.voidBill(1L, 1L, "运营"));
    }

    private List<WhBillingUsage> usages(String[] amounts, String... callNos) {
        List<WhBillingUsage> list = new ArrayList<>();
        for (int i = 0; i < amounts.length; i++) {
            WhBillingUsage usage = new WhBillingUsage();
            usage.setId((long) (i + 1));
            usage.setTenantId(88L);
            usage.setOrgId(0L);
            usage.setPeriod("2026-12");
            usage.setCallNo(callNos.length > i ? callNos[i] : "WH-" + i);
            usage.setAmount(new BigDecimal(amounts[i]));
            usage.setLineCost(new BigDecimal("1.00"));
            usage.setDeleteFlag(0);
            list.add(usage);
        }
        return list;
    }

    private WhBillingRule rule(String mode, String unitPrice, int freeMinutes) {
        WhBillingRule rule = new WhBillingRule();
        rule.setBillingMode(mode);
        rule.setUnitPrice(new BigDecimal(unitPrice));
        rule.setFreeMinutes(freeMinutes);
        return rule;
    }

    private WhBillingInvoice invoice(BigDecimal total, BigDecimal minute, int minutes) {
        WhBillingInvoice invoice = new WhBillingInvoice();
        invoice.setId(1L);
        invoice.setTenantId(88L);
        invoice.setOrgId(0L);
        invoice.setPeriod("2026-12");
        invoice.setBillNo("BL2026121");
        invoice.setStatus("UNPAID");
        invoice.setTotalAmount(total);
        invoice.setMinuteAmount(minute);
        invoice.setSeatAmount(BigDecimal.ZERO);
        invoice.setMonthlyAmount(BigDecimal.ZERO);
        invoice.setAdjustAmount(BigDecimal.ZERO);
        invoice.setTotalMinutes(minutes);
        invoice.setTotalCalls(minutes);
        invoice.setTotalLineCost(BigDecimal.ZERO);
        invoice.setGrossProfit(BigDecimal.ZERO);
        return invoice;
    }
}
