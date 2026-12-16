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
 * 外呼平台-用量流水（一通电话一条，作为账单明细依据）
 *
 * @author mcf
 * @since 2026-11-20
 */
@Data
@TableName(value = "wh_billing_usage")
@ApiModel(value = "WhBillingUsage", description = "外呼平台-用量流水")
public class WhBillingUsage {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "租户")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "组织，0=租户级")
    @TableField(value = "org_id")
    private Long orgId;

    @ApiModelProperty(value = "命中的计费规则id")
    @TableField(value = "rule_id")
    private Long ruleId;

    @ApiModelProperty(value = "线路id")
    @TableField(value = "line_id")
    private Long lineId;

    @ApiModelProperty(value = "命中的线路费率id")
    @TableField(value = "line_rate_id")
    private Long lineRateId;

    @ApiModelProperty(value = "通话记录id")
    @TableField(value = "call_record_id")
    private Long callRecordId;

    @ApiModelProperty(value = "通话单号")
    @TableField(value = "call_no")
    private String callNo;

    @ApiModelProperty(value = "坐席用户id")
    @TableField(value = "caller_user_id")
    private Long callerUserId;

    @ApiModelProperty(value = "坐席姓名")
    @TableField(value = "caller_user_name")
    private String callerUserName;

    @ApiModelProperty(value = "通话时长（秒）")
    @TableField(value = "duration_sec")
    private Integer durationSec;

    @ApiModelProperty(value = "计费时长（秒），已含最低计费时长补足")
    @TableField(value = "billable_sec")
    private Integer billableSec;

    @ApiModelProperty(value = "计费切片数（6秒/片）")
    @TableField(value = "billable_slices")
    private Integer billableSlices;

    @ApiModelProperty(value = "计费分钟数")
    @TableField(value = "billable_minutes")
    private Integer billableMinutes;

    @ApiModelProperty(value = "计费模式")
    @TableField(value = "billing_mode")
    private String billingMode;

    @ApiModelProperty(value = "元/分钟")
    @TableField(value = "unit_price")
    private BigDecimal unitPrice;

    @ApiModelProperty(value = "线路单价快照（元/分钟）")
    @TableField(value = "line_unit_price")
    private BigDecimal lineUnitPrice;

    @ApiModelProperty(value = "元/坐席/月")
    @TableField(value = "seat_price")
    private BigDecimal seatPrice;

    @ApiModelProperty(value = "本条用量金额")
    @TableField(value = "amount")
    private BigDecimal amount;

    @ApiModelProperty(value = "线路成本（元，6位小数）")
    @TableField(value = "line_cost")
    private BigDecimal lineCost;

    @ApiModelProperty(value = "用量日期")
    @TableField(value = "usage_date")
    private Date usageDate;

    @ApiModelProperty(value = "账期 yyyy-MM")
    @TableField(value = "period")
    private String period;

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
