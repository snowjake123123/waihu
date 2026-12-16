package com.huake.erp.wh.service;

import com.huake.erp.wh.dao.mapper.WhArrearsMapper;
import com.huake.erp.wh.dao.mapper.WhBillingInvoiceMapper;
import com.huake.erp.wh.dao.mapper.WhBillingRuleMapper;
import com.huake.erp.wh.dao.mapper.WhBillingUsageMapper;
import com.huake.erp.wh.dao.mapper.WhLineRateMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAppMapper;
import com.huake.erp.wh.dao.mapper.WhTenantAccountMapper;
import com.huake.erp.wh.entity.WhArrears;
import com.huake.erp.wh.entity.WhBillingRule;
import com.huake.erp.wh.entity.WhBillingUsage;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhLineRate;
import com.huake.erp.wh.entity.WhPhoneAuth;
import com.huake.erp.wh.entity.WhTenantAccount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 计费结算回归测试：仅接通计费、按最终时长补差、并发累加不丢费
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhBillingServiceTest {

    @Mock
    private WhBillingRuleMapper whBillingRuleMapper;

    @Mock
    private WhBillingUsageMapper whBillingUsageMapper;

    @Mock
    private WhBillingInvoiceMapper whBillingInvoiceMapper;

    @Mock
    private WhPhoneAuthMapper whPhoneAuthMapper;

    @Mock
    private WhPlatformAppMapper whPlatformAppMapper;

    @Mock
    private WhTenantAccountMapper whTenantAccountMapper;

    @Mock
    private WhArrearsMapper whArrearsMapper;

    @Mock
    private WhLineRateMapper whLineRateMapper;

    @Mock
    private WhLineSettings whLineSettings;

    @InjectMocks
    private WhBillingService whBillingService;

    @BeforeEach
    void setUp() {
        // 无自定义规则时按默认 0.15 元/分钟
        when(whBillingRuleMapper.selectList(any())).thenReturn(Collections.emptyList());
        // 线路一期口径：默认 6 秒切片
        when(whLineSettings.billingStep()).thenReturn(6);
    }

    @Test
    @DisplayName("未接通不产生费用，用量金额为 0")
    void notConnectedIsNotBilled() {
        when(whBillingUsageMapper.selectOne(any())).thenReturn(null);
        when(whBillingUsageMapper.insert(any(WhBillingUsage.class))).thenReturn(1);

        BigDecimal fee = whBillingService.settle(record(2001L, "DIALING"), "NO_ANSWER", 10, 88L, 0L);

        assertEquals(new BigDecimal("0.00"), fee);
        ArgumentCaptor<WhBillingUsage> captor = ArgumentCaptor.forClass(WhBillingUsage.class);
        verify(whBillingUsageMapper).insert(captor.capture());
        assertEquals(0, captor.getValue().getAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, captor.getValue().getBillableMinutes());
        assertEquals(10, captor.getValue().getDurationSec());
        verifyNoInteractions(whPhoneAuthMapper);
        verifyNoInteractions(whTenantAccountMapper);
    }

    @Test
    @DisplayName("先 NO_ANSWER 后 CONNECTED 60s：在原用量上补差，不再返回 0")
    void connectedAfterNoAnswerRecomputesFee() {
        WhBillingUsage exist = usage(2002L, 0.00, 0, 0);
        when(whBillingUsageMapper.selectOne(any())).thenReturn(exist);
        when(whPhoneAuthMapper.addMonthUsage(any(), any(), any(), anyInt())).thenReturn(1);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenReturn(account(new BigDecimal("10.00")));
        when(whTenantAccountMapper.applySettlement(any(), any(), any(), any())).thenReturn(1);

        BigDecimal fee = whBillingService.settle(record(2002L, "NO_ANSWER"), "CONNECTED", 60, 88L, 0L);

        assertEquals(new BigDecimal("0.15"), fee);
        ArgumentCaptor<BigDecimal> feeCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(whPhoneAuthMapper).addMonthUsage(eq(88L), eq(5L), feeCaptor.capture(), eq(1));
        assertEquals(new BigDecimal("0.15"), feeCaptor.getValue());
        verify(whBillingUsageMapper).update(any(), any());
        verify(whBillingUsageMapper, never()).insert(any(WhBillingUsage.class));
        // 余额充足，不产生欠费，账户状态保持正常
        ArgumentCaptor<BigDecimal> arrearsCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(whTenantAccountMapper).applySettlement(eq(900L), eq(new BigDecimal("0.15")),
                arrearsCaptor.capture(), eq(1));
        assertEquals(0, arrearsCaptor.getValue().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("时长从 60s 变为 999999s：金额按最终时长重算，与时长保持一致")
    void longerDurationRecomputesFee() {
        when(whBillingUsageMapper.selectOne(any())).thenReturn(usage(2003L, 0.15, 1, 60));
        when(whPhoneAuthMapper.addMonthUsage(any(), any(), any(), anyInt())).thenReturn(1);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenReturn(account(new BigDecimal("10.00")));
        when(whTenantAccountMapper.applySettlement(any(), any(), any(), any())).thenReturn(1);
        BigDecimal fee = whBillingService.settle(record(2003L, "CONNECTED"), "CONNECTED", 999999, 88L, 0L);

        // 6 秒切片：ceil(999999 / 6) = 166667 片 × 0.015 = 2500.005，保留 4 位精度
        assertEquals(new BigDecimal("2500.005"), fee);
        ArgumentCaptor<BigDecimal> feeCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(whPhoneAuthMapper).addMonthUsage(eq(88L), eq(5L), feeCaptor.capture(), eq(0));
        assertEquals(new BigDecimal("2499.855"), feeCaptor.getValue());
        ArgumentCaptor<BigDecimal> arrearsCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(whTenantAccountMapper).applySettlement(eq(900L), eq(new BigDecimal("10.00")),
                arrearsCaptor.capture(), eq(1));
        assertEquals(new BigDecimal("2489.855"), arrearsCaptor.getValue());
    }

    @Test
    @DisplayName("用量唯一键冲突时保留已有费用，不覆盖成 0")
    void duplicateUsageKeepsExistingFee() {
        WhBillingUsage exist = usage(2004L, 0.15, 1, 60);
        when(whBillingUsageMapper.selectOne(any())).thenReturn(null, exist);
        when(whBillingUsageMapper.insert(any(WhBillingUsage.class))).thenThrow(new DuplicateKeyException("uk_usage_record"));

        BigDecimal fee = whBillingService.settle(record(2004L, "CONNECTED"), "CONNECTED", 60, 88L, 0L);

        assertEquals(new BigDecimal("0.15"), fee);
        verify(whBillingUsageMapper, never()).update(any(), any());
        verifyNoInteractions(whPhoneAuthMapper);
        verifyNoInteractions(whTenantAccountMapper);
    }

    @Test
    @DisplayName("信用额度临界：欠费 4.80 + 本次 0.15 = 4.95，不应提前限制")
    void creditLimitEdgeDoesNotTriggerEarly() {
        when(whBillingUsageMapper.selectOne(any())).thenReturn(null);
        when(whBillingUsageMapper.insert(any(WhBillingUsage.class))).thenReturn(1);
        when(whPhoneAuthMapper.addMonthUsage(any(), any(), any(), anyInt())).thenReturn(1);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L))
                .thenReturn(account(new BigDecimal("0.00"), new BigDecimal("5.00"), new BigDecimal("4.80")));
        when(whTenantAccountMapper.applySettlement(any(), any(), any(), any())).thenReturn(1);

        BigDecimal fee = whBillingService.settle(record(2005L, "CONNECTED"), "CONNECTED", 60, 88L, 0L);

        assertEquals(new BigDecimal("0.15"), fee);
        ArgumentCaptor<BigDecimal> arrearsCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        // 状态必须基于旧欠费 4.80 + 0.15 = 4.95 判断，保持 1（正常）
        verify(whTenantAccountMapper).applySettlement(eq(900L), any(), arrearsCaptor.capture(), eq(1));
        assertEquals(0, arrearsCaptor.getValue().compareTo(new BigDecimal("0.15")));
    }

    @Test
    @DisplayName("信用额度超额：欠费 4.90 + 本次 0.15 = 5.05，状态置为限制")
    void creditLimitExceededMarksLimited() {
        when(whBillingUsageMapper.selectOne(any())).thenReturn(null);
        when(whBillingUsageMapper.insert(any(WhBillingUsage.class))).thenReturn(1);
        when(whPhoneAuthMapper.addMonthUsage(any(), any(), any(), anyInt())).thenReturn(1);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L))
                .thenReturn(account(new BigDecimal("0.00"), new BigDecimal("5.00"), new BigDecimal("4.90")));
        when(whTenantAccountMapper.applySettlement(any(), any(), any(), any())).thenReturn(1);

        whBillingService.settle(record(2006L, "CONNECTED"), "CONNECTED", 60, 88L, 0L);

        verify(whTenantAccountMapper).applySettlement(eq(900L), any(), any(), eq(2));
    }

    @Test
    @DisplayName("同一坐席 6 通并发回调：月话费与欠费按原子增量累计，不丢 0.60")
    void concurrentCallbacksAccumulateAtomically() throws Exception {
        int calls = 6;
        when(whBillingUsageMapper.selectOne(any())).thenReturn(null);
        when(whBillingUsageMapper.insert(any(WhBillingUsage.class))).thenReturn(1);

        AtomicReference<BigDecimal> monthFee = new AtomicReference<>(BigDecimal.ZERO);
        AtomicInteger callCount = new AtomicInteger(0);
        when(whPhoneAuthMapper.addMonthUsage(any(), any(), any(), anyInt())).thenAnswer(invocation -> {
            BigDecimal delta = invocation.getArgument(2);
            int countDelta = invocation.getArgument(3);
            monthFee.updateAndGet(current -> current.add(delta));
            callCount.addAndGet(countDelta);
            return 1;
        });

        AtomicReference<BigDecimal> balance = new AtomicReference<>(BigDecimal.ZERO);
        AtomicReference<BigDecimal> arrears = new AtomicReference<>(BigDecimal.ZERO);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenAnswer(invocation -> {
            WhTenantAccount current = account(balance.get());
            current.setArrearsAmount(arrears.get());
            return current;
        });
        when(whTenantAccountMapper.applySettlement(any(), any(), any(), any())).thenAnswer(invocation -> {
            BigDecimal paid = invocation.getArgument(1);
            BigDecimal arrearsDelta = invocation.getArgument(2);
            balance.updateAndGet(current -> current.subtract(paid).max(BigDecimal.ZERO));
            arrears.updateAndGet(current -> current.add(arrearsDelta));
            return 1;
        });

        ExecutorService pool = Executors.newFixedThreadPool(calls);
        CountDownLatch ready = new CountDownLatch(calls);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(calls);
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());
        for (int i = 0; i < calls; i++) {
            long callId = 3001L + i;
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    whBillingService.settle(record(callId, "CONNECTED"), "CONNECTED", 60, 88L, 0L);
                } catch (Throwable e) {
                    errors.add(e);
                } finally {
                    done.countDown();
                }
            });
        }
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS));
        pool.shutdownNow();

        assertTrue(errors.isEmpty(), "并发结算出现异常：" + errors);
        assertEquals(new BigDecimal("0.90"), monthFee.get());
        assertEquals(6, callCount.get());
        // 余额为 0：6 通各欠 0.15，欠费必须累计 0.90
        assertEquals(new BigDecimal("0.90"), arrears.get());
        assertEquals(0, balance.get().compareTo(BigDecimal.ZERO));
        verify(whPhoneAuthMapper, never()).updateById(any(WhPhoneAuth.class));
        verify(whTenantAccountMapper, never()).updateById(any(WhTenantAccount.class));
    }

    @Test
    @DisplayName("线路口径：5 秒接通按最低 30 秒计费，6 秒切片金额 0.075")
    void sixSecondSlicingWithMinimumThirtySeconds() {
        when(whBillingUsageMapper.selectOne(any())).thenReturn(null);
        when(whBillingUsageMapper.insert(any(WhBillingUsage.class))).thenReturn(1);
        when(whPhoneAuthMapper.addMonthUsage(any(), any(), any(), anyInt())).thenReturn(1);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenReturn(account(new BigDecimal("10.00")));
        when(whTenantAccountMapper.applySettlement(any(), any(), any(), any())).thenReturn(1);

        BigDecimal fee = whBillingService.settle(record(2100L, "CONNECTED"), "CONNECTED", 5, 88L, 0L);

        // 最低 30 秒 = 5 个 6 秒切片 × 0.015 = 0.075，保留 4 位精度
        assertEquals(new BigDecimal("0.075"), fee);
        ArgumentCaptor<WhBillingUsage> captor = ArgumentCaptor.forClass(WhBillingUsage.class);
        verify(whBillingUsageMapper).insert(captor.capture());
        WhBillingUsage usage = captor.getValue();
        assertEquals(30, usage.getBillableSec());
        assertEquals(5, usage.getBillableSlices());
        assertEquals(1, usage.getBillableMinutes());
        assertEquals(0, usage.getLineCost().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("BL-05：60 秒 0.12 元/分钟规则下 61 秒计 0.132，不落库为 0.13")
    void sixtyOneSecondsKeepsFourDecimalPrecision() {
        WhBillingRule rule = new WhBillingRule();
        rule.setId(5L);
        rule.setTenantId(88L);
        rule.setOrgId(0L);
        rule.setStatus(1);
        rule.setDeleteFlag(0);
        rule.setBillingMode("MINUTE");
        rule.setUnitPrice(new BigDecimal("0.12"));
        rule.setBillStepSec(6);
        rule.setMinBillSec(30);
        rule.setMinCharge(BigDecimal.ZERO);
        when(whBillingRuleMapper.selectList(any())).thenReturn(Collections.singletonList(rule));
        when(whBillingUsageMapper.selectOne(any())).thenReturn(null);
        when(whBillingUsageMapper.insert(any(WhBillingUsage.class))).thenReturn(1);
        when(whPhoneAuthMapper.addMonthUsage(any(), any(), any(), anyInt())).thenReturn(1);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenReturn(account(new BigDecimal("10.00")));
        when(whTenantAccountMapper.applySettlement(any(), any(), any(), any())).thenReturn(1);

        BigDecimal fee = whBillingService.settle(record(2102L, "CONNECTED"), "CONNECTED", 61, 88L, 0L);

        // 61 秒 = 11 个 6 秒切片 × 0.012 = 0.132
        assertEquals(new BigDecimal("0.132"), fee);
        ArgumentCaptor<WhBillingUsage> captor = ArgumentCaptor.forClass(WhBillingUsage.class);
        verify(whBillingUsageMapper).insert(captor.capture());
        assertEquals(0, captor.getValue().getAmount().compareTo(new BigDecimal("0.132")));
        assertEquals(11, captor.getValue().getBillableSlices());
    }

    @Test
    @DisplayName("BL-12：显式 line.billing.step=60 回退旧口径，61 秒按 2 分钟计 0.30")
    void explicitSixtySecondStepRollsBack() {
        when(whLineSettings.billingStep()).thenReturn(60);
        when(whBillingUsageMapper.selectOne(any())).thenReturn(null);
        when(whBillingUsageMapper.insert(any(WhBillingUsage.class))).thenReturn(1);
        when(whPhoneAuthMapper.addMonthUsage(any(), any(), any(), anyInt())).thenReturn(1);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenReturn(account(new BigDecimal("10.00")));
        when(whTenantAccountMapper.applySettlement(any(), any(), any(), any())).thenReturn(1);

        BigDecimal fee = whBillingService.settle(record(2103L, "CONNECTED"), "CONNECTED", 61, 88L, 0L);

        assertEquals(new BigDecimal("0.30"), fee);
        ArgumentCaptor<WhBillingUsage> captor = ArgumentCaptor.forClass(WhBillingUsage.class);
        verify(whBillingUsageMapper).insert(captor.capture());
        WhBillingUsage usage = captor.getValue();
        assertEquals(120, usage.getBillableSec());
        assertEquals(2, usage.getBillableMinutes());
        assertEquals(0, usage.getAmount().compareTo(new BigDecimal("0.30")));
    }

    @Test
    @DisplayName("0 秒边界：接通但 duration=0 不计费，0 片 0 元")
    void zeroDurationConnectedIsNotBilled() {
        when(whBillingUsageMapper.selectOne(any())).thenReturn(null);
        when(whBillingUsageMapper.insert(any(WhBillingUsage.class))).thenReturn(1);

        BigDecimal fee = whBillingService.settle(record(2104L, "CONNECTED"), "CONNECTED", 0, 88L, 0L);

        assertEquals(new BigDecimal("0.00"), fee);
        ArgumentCaptor<WhBillingUsage> captor = ArgumentCaptor.forClass(WhBillingUsage.class);
        verify(whBillingUsageMapper).insert(captor.capture());
        WhBillingUsage usage = captor.getValue();
        assertEquals(0, usage.getBillableSec());
        assertEquals(0, usage.getBillableSlices());
        assertEquals(0, usage.getBillableMinutes());
        assertEquals(0, usage.getAmount().compareTo(BigDecimal.ZERO));
        verifyNoInteractions(whPhoneAuthMapper);
        verifyNoInteractions(whTenantAccountMapper);
    }

    @Test
    @DisplayName("线路口径：61 秒客户费 0.165，线路成本按 0.12 元/分钟算 0.132")
    void lineRateCostUsesSameSixSecondSlices() {
        WhCallRecord record = record(2101L, "CONNECTED");
        record.setLineId(500L);
        WhLineRate rate = new WhLineRate();
        rate.setId(77L);
        rate.setLineId(500L);
        rate.setTenantId(88L);
        rate.setUnitPrice(new BigDecimal("0.12"));
        rate.setCrossPeriod("FIRST");
        rate.setStatus(1);
        rate.setDeleteFlag(0);
        when(whLineRateMapper.selectList(any())).thenReturn(Collections.singletonList(rate));
        when(whBillingUsageMapper.selectOne(any())).thenReturn(null);
        when(whBillingUsageMapper.insert(any(WhBillingUsage.class))).thenReturn(1);
        when(whPhoneAuthMapper.addMonthUsage(any(), any(), any(), anyInt())).thenReturn(1);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenReturn(account(new BigDecimal("10.00")));
        when(whTenantAccountMapper.applySettlement(any(), any(), any(), any())).thenReturn(1);

        BigDecimal fee = whBillingService.settle(record, "CONNECTED", 61, 88L, 0L);

        // 61 秒 = ceil(61 / 6) = 11 片，客户费 11 × 0.015 = 0.165
        assertEquals(new BigDecimal("0.165"), fee);
        ArgumentCaptor<WhBillingUsage> captor = ArgumentCaptor.forClass(WhBillingUsage.class);
        verify(whBillingUsageMapper).insert(captor.capture());
        WhBillingUsage usage = captor.getValue();
        assertEquals(11, usage.getBillableSlices());
        assertEquals(500L, usage.getLineId());
        assertEquals(77L, usage.getLineRateId());
        assertEquals(0, usage.getLineUnitPrice().compareTo(new BigDecimal("0.12")));
        assertEquals(0, usage.getLineCost().compareTo(new BigDecimal("0.132")));
    }

    @Test
    @DisplayName("F1：CDR 二次结算欠费明细按通话补差，不再插新行撞唯一键被吞")
    void arrearsDetailIsToppedUpByCall() {
        WhBillingRule rule = new WhBillingRule();
        rule.setId(5L);
        rule.setTenantId(88L);
        rule.setOrgId(0L);
        rule.setStatus(1);
        rule.setDeleteFlag(0);
        rule.setBillingMode("MINUTE");
        rule.setUnitPrice(new BigDecimal("0.12"));
        rule.setBillStepSec(6);
        rule.setMinBillSec(30);
        rule.setMinCharge(BigDecimal.ZERO);
        when(whBillingRuleMapper.selectList(any())).thenReturn(Collections.singletonList(rule));
        // 首次结算 60s → 0.12 元，明细行已存在
        when(whBillingUsageMapper.selectOne(any())).thenReturn(usage(5001L, 0.12, 1, 60));
        when(whPhoneAuthMapper.addMonthUsage(any(), any(), any(), anyInt())).thenReturn(1);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenReturn(account(new BigDecimal("0.00")));
        when(whTenantAccountMapper.applySettlement(any(), any(), any(), any())).thenReturn(1);
        when(whArrearsMapper.topUpByCallRecord(eq(5001L), any(BigDecimal.class), anyString())).thenReturn(1);

        // CDR 回报 120s → 0.24 元，差额 0.12 全部欠费
        BigDecimal fee = whBillingService.settle(record(5001L, "CONNECTED"), "CONNECTED", 120, 88L, 0L);

        assertEquals(new BigDecimal("0.24"), fee);
        ArgumentCaptor<BigDecimal> deltaCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(whArrearsMapper).topUpByCallRecord(eq(5001L), deltaCaptor.capture(), anyString());
        assertEquals(0, deltaCaptor.getValue().compareTo(new BigDecimal("0.12")));
        // 已有明细行：只补差，绝不重复插入
        verify(whArrearsMapper, never()).insert(any(WhArrears.class));
    }

    @Test
    @DisplayName("F1：首次欠费仍插明细行，并发撞唯一键后改为补差")
    void arrearsDetailFallsBackToTopUpOnDuplicate() {
        when(whBillingUsageMapper.selectOne(any())).thenReturn(null);
        when(whBillingUsageMapper.insert(any(WhBillingUsage.class))).thenReturn(1);
        when(whPhoneAuthMapper.addMonthUsage(any(), any(), any(), anyInt())).thenReturn(1);
        when(whTenantAccountMapper.selectByTenantForUpdate(88L)).thenReturn(account(new BigDecimal("0.00")));
        when(whTenantAccountMapper.applySettlement(any(), any(), any(), any())).thenReturn(1);
        when(whArrearsMapper.topUpByCallRecord(eq(5002L), any(BigDecimal.class), anyString())).thenReturn(0, 1);
        when(whArrearsMapper.insert(any(WhArrears.class))).thenThrow(new DuplicateKeyException("uk_arrears_call"));

        whBillingService.settle(record(5002L, "CONNECTED"), "CONNECTED", 60, 88L, 0L);

        verify(whArrearsMapper, times(2)).topUpByCallRecord(eq(5002L), any(BigDecimal.class), anyString());
        verify(whArrearsMapper).insert(any(WhArrears.class));
    }

    private WhCallRecord record(Long id, String status) {
        WhCallRecord record = new WhCallRecord();
        record.setId(id);
        record.setTenantId(88L);
        record.setCallNo("WH-BILL-" + id);
        record.setCallTime(new Date());
        record.setStatus(status);
        record.setDurationSec(0);
        record.setCallerUserId(5L);
        record.setCallerUserName("测试坐席");
        record.setFee(BigDecimal.ZERO);
        return record;
    }

    private WhBillingUsage usage(Long callRecordId, double amount, int minutes, int duration) {
        WhBillingUsage usage = new WhBillingUsage();
        usage.setId(900L);
        usage.setTenantId(88L);
        usage.setCallRecordId(callRecordId);
        usage.setAmount(new BigDecimal(String.valueOf(amount)));
        usage.setBillableMinutes(minutes);
        usage.setDurationSec(duration);
        // 与 6 秒切片口径保持一致，避免测试数据触发无意义的切片回填更新
        usage.setBillableSec(duration <= 0 ? 0 : Math.max(duration, 30));
        usage.setBillableSlices(duration <= 0 ? 0 : (Math.max(duration, 30) + 5) / 6);
        usage.setPeriod("2026-12");
        usage.setDeleteFlag(0);
        return usage;
    }

    private WhTenantAccount account(BigDecimal balance) {
        return account(balance, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    private WhTenantAccount account(BigDecimal balance, BigDecimal creditLimit, BigDecimal arrears) {
        WhTenantAccount account = new WhTenantAccount();
        account.setId(900L);
        account.setTenantId(88L);
        account.setBalance(balance);
        account.setCreditLimit(creditLimit);
        account.setArrearsAmount(arrears);
        account.setStatus(1);
        return account;
    }
}
