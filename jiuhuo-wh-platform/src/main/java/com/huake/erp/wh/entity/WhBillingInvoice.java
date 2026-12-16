package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 外呼平台-账单（按租户/组织/月份出账）
 *
 * @author mcf
 * @since 2026-11-20
 */
@Data
@TableName(value = "wh_billing_invoice")
@ApiModel(value = "WhBillingInvoice", description = "外呼平台-账单")
public class WhBillingInvoice {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "租户")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "组织，0=租户级")
    @TableField(value = "org_id")
    private Long orgId;

    @ApiModelProperty(value = "组织名称")
    @TableField(value = "org_name")
    private String orgName;

    @ApiModelProperty(value = "账单号 BL+yyyyMM+序号")
    @TableField(value = "bill_no")
    private String billNo;

    @ApiModelProperty(value = "账期 yyyy-MM")
    @TableField(value = "period")
    private String period;

    @ApiModelProperty(value = "账期起（含）")
    @TableField(value = "period_start")
    private Date periodStart;

    @ApiModelProperty(value = "账期止（含）")
    @TableField(value = "period_end")
    private Date periodEnd;

    @ApiModelProperty(value = "通话次数")
    @TableField(value = "total_calls")
    private Integer totalCalls;

    @ApiModelProperty(value = "通话分钟数")
    @TableField(value = "total_minutes")
    private Integer totalMinutes;

    @ApiModelProperty(value = "坐席数")
    @TableField(value = "seat_count")
    private Integer seatCount;

    @ApiModelProperty(value = "分钟费")
    @TableField(value = "minute_amount")
    private BigDecimal minuteAmount;

    @ApiModelProperty(value = "坐席费")
    @TableField(value = "seat_amount")
    private BigDecimal seatAmount;

    @ApiModelProperty(value = "包月费")
    @TableField(value = "monthly_amount")
    private BigDecimal monthlyAmount;

    @ApiModelProperty(value = "账单总额")
    @TableField(value = "total_amount")
    private BigDecimal totalAmount;

    @ApiModelProperty(value = "期初余额")
    @TableField(value = "period_start_balance")
    private BigDecimal periodStartBalance;

    @ApiModelProperty(value = "本期充值合计（含赠送）")
    @TableField(value = "recharge_amount")
    private BigDecimal rechargeAmount;

    @ApiModelProperty(value = "本期调整（补计/冲抵，可为负）")
    @TableField(value = "adjust_amount")
    private BigDecimal adjustAmount;

    @ApiModelProperty(value = "本期消费合计（=total_amount+adjust_amount）")
    @TableField(value = "consume_amount")
    private BigDecimal consumeAmount;

    @ApiModelProperty(value = "期末余额")
    @TableField(value = "period_end_balance")
    private BigDecimal periodEndBalance;

    @ApiModelProperty(value = "已开票金额")
    @TableField(value = "invoice_amount")
    private BigDecimal invoiceAmount;

    @ApiModelProperty(value = "毛利=total_amount-total_line_cost（仅平台可见）")
    @TableField(value = "gross_profit")
    private BigDecimal grossProfit;

    @ApiModelProperty(value = "本期线路成本合计（元），用于毛利")
    @TableField(value = "total_line_cost")
    private BigDecimal totalLineCost;

    @ApiModelProperty(value = "本期迟到补单条数")
    @TableField(value = "late_usage_count")
    private Integer lateUsageCount;

    @ApiModelProperty(value = "状态：UNPAID / PAID / VOID")
    @TableField(value = "status")
    private String status;

    @ApiModelProperty(value = "命中规则id")
    @TableField(value = "rule_id")
    private Long ruleId;

    @ApiModelProperty(value = "出账时规则快照")
    @TableField(value = "rule_snapshot")
    private String ruleSnapshot;

    @ApiModelProperty(value = "支付时间")
    @TableField(value = "paid_time")
    private Date paidTime;

    @ApiModelProperty(value = "应付日期")
    @TableField(value = "due_date")
    private Date dueDate;

    @ApiModelProperty(value = "备注")
    @TableField(value = "remark")
    private String remark;

    @ApiModelProperty(value = "创建时间")
    @TableField(value = "create_time")
    private Date createTime;

    @ApiModelProperty(value = "更新时间")
    @TableField(value = "update_time")
    private Date updateTime;

    @ApiModelProperty(value = "删除标记：0正常 1删除")
    @TableLogic
    @TableField(value = "delete_flag")
    private Integer deleteFlag;
}
