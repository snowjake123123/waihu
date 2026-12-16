package com.huake.erp.wh.vo.resp;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 企业端账单行视图。
 *
 * <p>刻意不包含线路成本与毛利字段，从 DTO 层隔离成本泄露面（不是前端隐藏）。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@ApiModel(value = "WhBillRespVo", description = "企业端账单行")
public class WhBillRespVo {

    @ApiModelProperty(value = "账单id")
    private Long id;

    @ApiModelProperty(value = "账单号")
    private String billNo;

    @ApiModelProperty(value = "账期 yyyy-MM")
    private String period;

    @ApiModelProperty(value = "账期起")
    private Date periodStart;

    @ApiModelProperty(value = "账期止")
    private Date periodEnd;

    @ApiModelProperty(value = "通话次数")
    private Integer totalCalls;

    @ApiModelProperty(value = "通话分钟数")
    private Integer totalMinutes;

    @ApiModelProperty(value = "坐席数")
    private Integer seatCount;

    @ApiModelProperty(value = "通话费")
    private BigDecimal minuteAmount;

    @ApiModelProperty(value = "坐席费")
    private BigDecimal seatAmount;

    @ApiModelProperty(value = "包月费")
    private BigDecimal monthlyAmount;

    @ApiModelProperty(value = "账单总额")
    private BigDecimal totalAmount;

    @ApiModelProperty(value = "本期调整")
    private BigDecimal adjustAmount;

    @ApiModelProperty(value = "本期消费合计")
    private BigDecimal consumeAmount;

    @ApiModelProperty(value = "本期充值合计")
    private BigDecimal rechargeAmount;

    @ApiModelProperty(value = "期初余额")
    private BigDecimal periodStartBalance;

    @ApiModelProperty(value = "期末余额")
    private BigDecimal periodEndBalance;

    @ApiModelProperty(value = "已开票金额")
    private BigDecimal invoiceAmount;

    @ApiModelProperty(value = "状态：UNPAID/PAID/VOID")
    private String status;

    @ApiModelProperty(value = "应付日期")
    private Date dueDate;

    @ApiModelProperty(value = "支付时间")
    private Date paidTime;
}
