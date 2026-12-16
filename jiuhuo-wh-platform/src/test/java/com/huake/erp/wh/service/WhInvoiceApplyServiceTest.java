package com.huake.erp.wh.service;

import com.huake.erp.wh.dao.mapper.WhBillingInvoiceMapper;
import com.huake.erp.wh.dao.mapper.WhInvoiceApplyMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhRechargeMapper;
import com.huake.erp.wh.entity.WhBillingInvoice;
import com.huake.erp.wh.entity.WhInvoiceApply;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 开票申请回归测试：额度校验、专票必填、状态流转、账单已开票金额回写。
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WhInvoiceApplyServiceTest {

    @Mock
    private WhInvoiceApplyMapper whInvoiceApplyMapper;
    @Mock
    private WhBillingInvoiceMapper whBillingInvoiceMapper;
    @Mock
    private WhRechargeMapper whRechargeMapper;
    @Mock
    private WhOperationAuditMapper whOperationAuditMapper;

    @InjectMocks
    private WhInvoiceApplyService whInvoiceApplyService;

    @Test
    @DisplayName("D7：申请金额超过可开票金额时拒绝并返回可用额度")
    void overInvoiceableRejected() {
        when(whBillingInvoiceMapper.sumPaidAmount(88L)).thenReturn(new BigDecimal("100.00"));
        when(whRechargeMapper.sumPaidPrincipal(88L)).thenReturn(new BigDecimal("100.00"));
        when(whInvoiceApplyMapper.sumIssuedAll(88L)).thenReturn(BigDecimal.ZERO);
        when(whInvoiceApplyMapper.sumInFlight(88L)).thenReturn(BigDecimal.ZERO);

        Map<String, Object> result = whInvoiceApplyService.apply(88L, body("150.00"), 1L, "财务");

        assertEquals(0x4A01, result.get("code"));
        assertEquals(new BigDecimal("100.00"), result.get("invoiceableAmount"));
    }

    @Test
    @DisplayName("专票缺少开户行等必填项直接拒绝")
    void specialInvoiceRequiresBankInfo() {
        Map<String, Object> body = body("10.00");
        body.put("invoiceType", "SPECIAL");
        body.put("taxNo", "91310000XXXX");

        assertThrows(IllegalArgumentException.class,
                () -> whInvoiceApplyService.apply(88L, body, 1L, "财务"));
    }

    @Test
    @DisplayName("提交成功：状态 APPLIED 且金额落库")
    void applySuccess() {
        when(whBillingInvoiceMapper.sumPaidAmount(88L)).thenReturn(new BigDecimal("100.00"));
        when(whRechargeMapper.sumPaidPrincipal(88L)).thenReturn(new BigDecimal("100.00"));
        when(whInvoiceApplyMapper.sumIssuedAll(88L)).thenReturn(BigDecimal.ZERO);
        when(whInvoiceApplyMapper.sumInFlight(88L)).thenReturn(BigDecimal.ZERO);
        when(whInvoiceApplyMapper.insert(any(WhInvoiceApply.class))).thenReturn(1);

        Map<String, Object> result = whInvoiceApplyService.apply(88L, body("10.00"), 1L, "财务");

        assertEquals("APPLIED", result.get("status"));
        assertEquals(new BigDecimal("10.00"), result.get("amount"));
        verify(whInvoiceApplyMapper).insert(any(WhInvoiceApply.class));
    }

    @Test
    @DisplayName("同一账单不能重复申请开票")
    void duplicateBillRejected() {
        Map<String, Object> body = body("10.00");
        body.put("billIds", Collections.singletonList(1L));
        WhBillingInvoice bill = new WhBillingInvoice();
        bill.setId(1L);
        bill.setTenantId(88L);
        bill.setBillNo("BL1");
        bill.setStatus("PAID");
        bill.setPeriod("2026-12");
        when(whBillingInvoiceMapper.selectBatchIds(any())).thenReturn(Collections.singletonList(bill));
        WhInvoiceApply exist = new WhInvoiceApply();
        exist.setApplyNo("IV-EXIST");
        exist.setBillIds("1");
        exist.setStatus("APPLIED");
        exist.setDeleteFlag(0);
        when(whInvoiceApplyMapper.selectList(any())).thenReturn(Collections.singletonList(exist));

        assertThrows(IllegalStateException.class,
                () -> whInvoiceApplyService.apply(88L, body, 1L, "财务"));
    }

    @Test
    @DisplayName("登记已开票：状态 ISSUED，并回写账单已开票金额")
    void issueWritesBackBillAmount() {
        WhInvoiceApply apply = new WhInvoiceApply();
        apply.setId(500L);
        apply.setApplyNo("IV500");
        apply.setTenantId(88L);
        apply.setAmount(new BigDecimal("60.00"));
        apply.setBillIds("1");
        apply.setStatus("APPROVED");
        apply.setDeleteFlag(0);
        when(whInvoiceApplyMapper.selectById(500L)).thenReturn(apply);
        when(whInvoiceApplyMapper.selectList(any())).thenReturn(Collections.singletonList(apply));
        WhBillingInvoice bill = new WhBillingInvoice();
        bill.setId(1L);
        bill.setTenantId(88L);
        bill.setBillNo("BL1");
        when(whBillingInvoiceMapper.selectById(1L)).thenReturn(bill);
        when(whBillingInvoiceMapper.updateById(any(WhBillingInvoice.class))).thenReturn(1);

        Map<String, Object> body = new HashMap<>();
        body.put("invoiceNo", "INV-001");
        Map<String, Object> result = whInvoiceApplyService.issue(500L, body, 1L, "财务");

        assertEquals("ISSUED", result.get("status"));
        assertEquals("ISSUED", apply.getStatus());
        assertEquals("INV-001", apply.getInvoiceNo());
        assertEquals(0, bill.getInvoiceAmount().compareTo(new BigDecimal("60.00")));
        verify(whBillingInvoiceMapper).updateById(any(WhBillingInvoice.class));
    }

    @Test
    @DisplayName("已开票申请不能撤销")
    void cancelIssuedRejected() {
        WhInvoiceApply apply = new WhInvoiceApply();
        apply.setId(501L);
        apply.setTenantId(88L);
        apply.setStatus("ISSUED");
        when(whInvoiceApplyMapper.selectById(501L)).thenReturn(apply);

        assertThrows(IllegalStateException.class,
                () -> whInvoiceApplyService.cancel(501L, 88L, 1L, "财务"));
    }

    private Map<String, Object> body(String amount) {
        Map<String, Object> body = new HashMap<>();
        body.put("title", "上海久火物流有限公司");
        body.put("amount", new BigDecimal(amount));
        body.put("invoiceType", "ELECTRONIC");
        return body;
    }
}
