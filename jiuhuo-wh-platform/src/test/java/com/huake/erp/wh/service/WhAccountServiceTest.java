package com.huake.erp.wh.service;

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
import com.huake.erp.wh.entity.WhRecharge;
import com.huake.erp.wh.entity.WhTenantAccount;
import com.huake.erp.wh.platform.WhPlatformResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 充值到账与账单支付回归测试：幂等、上账顺序、赠送分离、欠费冲销。
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WhAccountServiceTest {

    @Mock
    private WhRechargeMapper whRechargeMapper;
    @Mock
    private WhAccountFlowMapper whAccountFlowMapper;
    @Mock
    private WhTenantAccountMapper whTenantAccountMapper;
    @Mock
    private WhArrearsMapper whArrearsMapper;
    @Mock
    private WhBillingInvoiceMapper whBillingInvoiceMapper;
    @Mock
    private WhBillingUsageMapper whBillingUsageMapper;
    @Mock
    private WhOperationAuditMapper whOperationAuditMapper;
    @Mock
    private WhPlatformResolver whPlatformResolver;

    @InjectMocks
    private WhAccountService whAccountService;

    @Test
    @DisplayName("D1：已到账充值单重复确认直接返回，不重复上账")
    void confirmIsIdempotent() {
        WhRecharge recharge = recharge("PAID", new BigDecimal("10000.00"), new BigDecimal("500.00"));
        recharge.setBalanceBefore(new BigDecimal("100.00"));
        recharge.setBalanceAfter(new BigDecimal("10600.00"));
        when(whRechargeMapper.selectByIdForUpdate(1L)).thenReturn(recharge);

        Map<String, Object> result = whAccountService.confirm(1L, null, 9L, "运营");

        assertEquals("RC-1", result.get("rechargeNo"));
        assertEquals(new BigDecimal("10000.00"), result.get("amount"));
        verifyNoInteractions(whTenantAccountMapper);
        verifyNoInteractions(whAccountFlowMapper);
    }

    @Test
    @DisplayName("D2：充值 10000 + 赠送 500 → 余额 +10500，流水两条且金额分离")
    void confirmWritesSeparateRechargeAndGiftFlows() {
        WhRecharge recharge = recharge("UNPAID", new BigDecimal("10000.00"), new BigDecimal("500.00"));
        when(whRechargeMapper.selectByIdForUpdate(1L)).thenReturn(recharge);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenReturn(account(new BigDecimal("100.00")));
        when(whArrearsMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(whAccountFlowMapper.insert(any(WhAccountFlow.class))).thenReturn(1);

        Map<String, Object> result = whAccountService.confirm(1L, null, 9L, "运营");

        ArgumentCaptor<WhAccountFlow> flowCaptor = ArgumentCaptor.forClass(WhAccountFlow.class);
        verify(whAccountFlowMapper, times(2)).insert(flowCaptor.capture());
        List<WhAccountFlow> flows = flowCaptor.getAllValues();
        assertEquals("RECHARGE", flows.get(0).getFlowType());
        assertEquals(0, flows.get(0).getAmount().compareTo(new BigDecimal("10000.00")));
        assertEquals(1, flows.get(0).getDirection());
        assertEquals("GIFT", flows.get(1).getFlowType());
        assertEquals(0, flows.get(1).getAmount().compareTo(new BigDecimal("500.00")));

        ArgumentCaptor<WhTenantAccount> accountCaptor = ArgumentCaptor.forClass(WhTenantAccount.class);
        verify(whTenantAccountMapper).updateById(accountCaptor.capture());
        assertEquals(0, accountCaptor.getValue().getBalance().compareTo(new BigDecimal("10600.00")));
        assertEquals(0, accountCaptor.getValue().getTotalRecharge().compareTo(new BigDecimal("10500.00")));

        assertEquals("PAID", recharge.getPayStatus());
        assertEquals(0, recharge.getBalanceBefore().compareTo(new BigDecimal("100.00")));
        assertEquals(0, recharge.getBalanceAfter().compareTo(new BigDecimal("10600.00")));
        assertEquals(new BigDecimal("10600.00"), result.get("balanceAfter"));
    }

    @Test
    @DisplayName("D3：欠费停用租户充值后余额恢复、欠费逐笔冲销并写 ARREARS_PAY 流水")
    void confirmOffsetsArrearsAndRestoresStatus() {
        WhRecharge recharge = recharge("UNPAID", new BigDecimal("100.00"), BigDecimal.ZERO);
        when(whRechargeMapper.selectByIdForUpdate(1L)).thenReturn(recharge);
        WhTenantAccount account = account(BigDecimal.ZERO);
        account.setStatus(2);
        account.setArrearsAmount(new BigDecimal("40.00"));
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenReturn(account);
        WhArrears arrears = new WhArrears();
        arrears.setId(700L);
        arrears.setTenantId(88L);
        arrears.setOrgId(0L);
        arrears.setCallNo("WH-ARREARS");
        arrears.setAmount(new BigDecimal("40.00"));
        arrears.setPaidAmount(BigDecimal.ZERO);
        arrears.setStatus("UNPAID");
        arrears.setDeleteFlag(0);
        when(whArrearsMapper.selectList(any())).thenReturn(Collections.singletonList(arrears));
        when(whAccountFlowMapper.insert(any(WhAccountFlow.class))).thenReturn(1);

        Map<String, Object> result = whAccountService.confirm(1L, null, 9L, "运营");

        assertEquals(1, result.get("tenantStatus"));
        assertEquals("PAID", arrears.getStatus());
        assertEquals(0, arrears.getPaidAmount().compareTo(new BigDecimal("40.00")));
        ArgumentCaptor<WhAccountFlow> flowCaptor = ArgumentCaptor.forClass(WhAccountFlow.class);
        verify(whAccountFlowMapper, times(2)).insert(flowCaptor.capture());
        WhAccountFlow arrearsFlow = flowCaptor.getAllValues().get(1);
        assertEquals("ARREARS_PAY", arrearsFlow.getFlowType());
        assertEquals(-1, arrearsFlow.getDirection());
        assertEquals(0, account.getBalance().compareTo(new BigDecimal("60.00")));
        assertEquals(0, account.getArrearsAmount().compareTo(BigDecimal.ZERO));
        verify(whArrearsMapper).updateById(any(WhArrears.class));
    }

    @Test
    @DisplayName("退款：余额不足时拒绝")
    void refundRejectedWhenBalanceInsufficient() {
        WhRecharge recharge = recharge("PAID", new BigDecimal("100.00"), BigDecimal.ZERO);
        when(whRechargeMapper.selectByIdForUpdate(1L)).thenReturn(recharge);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenReturn(account(new BigDecimal("10.00")));

        assertThrows(IllegalStateException.class, () -> whAccountService.refund(1L, null, 9L, "运营"));
    }

    @Test
    @DisplayName("D4：默认不重复扣余额，只把账单置为已支付")
    void payBillDoesNotDoubleChargeByDefault() {
        when(whPlatformResolver.config(anyString(), anyString())).thenAnswer(inv -> inv.getArgument(1));
        WhBillingInvoice invoice = new WhBillingInvoice();
        invoice.setId(300L);
        invoice.setTenantId(88L);
        invoice.setBillNo("BL202612300");
        invoice.setStatus("UNPAID");
        invoice.setTotalAmount(new BigDecimal("50.00"));
        when(whBillingInvoiceMapper.selectById(300L)).thenReturn(invoice);
        when(whBillingInvoiceMapper.updateById(any(WhBillingInvoice.class))).thenReturn(1);

        Map<String, Object> result = whAccountService.payBill(300L, 88L, 9L, "财务");

        assertEquals("PAID", result.get("status"));
        assertFalse(Boolean.parseBoolean(String.valueOf(result.get("deducted"))));
        verifyNoInteractions(whTenantAccountMapper);
        assertEquals("PAID", invoice.getStatus());
        assertNotNull(invoice.getPaidTime());
    }

    @Test
    @DisplayName("开启 pay-deduct 时才扣余额并写 CONSUME 流水")
    void payBillDeductsWhenEnabled() {
        when(whPlatformResolver.config(eq("billing.invoice.pay-deduct"), anyString())).thenReturn("true");
        WhBillingInvoice invoice = new WhBillingInvoice();
        invoice.setId(301L);
        invoice.setTenantId(88L);
        invoice.setBillNo("BL202612301");
        invoice.setStatus("UNPAID");
        invoice.setTotalAmount(new BigDecimal("50.00"));
        invoice.setPeriod("2026-12");
        when(whBillingInvoiceMapper.selectById(301L)).thenReturn(invoice);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenReturn(account(new BigDecimal("100.00")));
        when(whAccountFlowMapper.insert(any(WhAccountFlow.class))).thenReturn(1);

        Map<String, Object> result = whAccountService.payBill(301L, 88L, 9L, "财务");

        assertEquals(true, result.get("deducted"));
        ArgumentCaptor<WhAccountFlow> captor = ArgumentCaptor.forClass(WhAccountFlow.class);
        verify(whAccountFlowMapper).insert(captor.capture());
        assertEquals("CONSUME", captor.getValue().getFlowType());
        assertEquals(0, captor.getValue().getAmount().compareTo(new BigDecimal("50.00")));
        verify(whTenantAccountMapper).updateById(any(WhTenantAccount.class));
    }

    @Test
    @DisplayName("Q1：账户流水保留 4 位小数，余额与流水净额一致（不再 0.075→0.08）")
    void flowKeepsFourDecimalsAndBalancesMatch() {
        when(whAccountFlowMapper.insert(any(WhAccountFlow.class))).thenReturn(1);

        String flowNo = ReflectionTestUtils.invokeMethod(whAccountService, "writeFlow",
                88L, 0L, "CONSUME", -1,
                new BigDecimal("0.075"), new BigDecimal("99.850"), new BigDecimal("99.775"),
                "CALL", 1L, "C1", "2026-12", "Q1 精度回归", 9L);

        assertNotNull(flowNo);
        ArgumentCaptor<WhAccountFlow> captor = ArgumentCaptor.forClass(WhAccountFlow.class);
        verify(whAccountFlowMapper).insert(captor.capture());
        WhAccountFlow flow = captor.getValue();
        assertEquals(4, flow.getAmount().scale());
        assertEquals(0, flow.getAmount().compareTo(new BigDecimal("0.0750")));
        assertEquals(0, flow.getBalanceBefore().compareTo(new BigDecimal("99.8500")));
        assertEquals(0, flow.getBalanceAfter().compareTo(new BigDecimal("99.7750")));
        // 账实一致：变动前余额 - 发生额 = 变动后余额
        assertEquals(0, flow.getBalanceBefore().subtract(flow.getAmount())
                .compareTo(flow.getBalanceAfter()));
    }

    private WhRecharge recharge(String payStatus, BigDecimal amount, BigDecimal gift) {
        WhRecharge recharge = new WhRecharge();
        recharge.setId(1L);
        recharge.setRechargeNo("RC-1");
        recharge.setOrderNo("BANK-1");
        recharge.setTenantId(88L);
        recharge.setOrgId(0L);
        recharge.setAmount(amount);
        recharge.setGiftAmount(gift);
        recharge.setPayStatus(payStatus);
        recharge.setDeleteFlag(0);
        return recharge;
    }

    private WhTenantAccount account(BigDecimal balance) {
        WhTenantAccount account = new WhTenantAccount();
        account.setId(900L);
        account.setTenantId(88L);
        account.setBalance(balance);
        account.setCreditLimit(BigDecimal.ZERO);
        account.setArrearsAmount(BigDecimal.ZERO);
        account.setTotalRecharge(BigDecimal.ZERO);
        account.setTotalConsumed(BigDecimal.ZERO);
        account.setStatus(1);
        return account;
    }
}
