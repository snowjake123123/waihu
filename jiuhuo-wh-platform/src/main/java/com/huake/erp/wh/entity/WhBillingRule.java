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
 * 外呼平台-计费规则（平台运营方按租户/组织配置）
 *
 * @author mcf
 * @since 2026-11-20
 */
@Data
@TableName(value = "wh_billing_rule")
@ApiModel(value = "WhBillingRule", description = "外呼平台-计费规则")
public class WhBillingRule {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "计费对象租户")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "计费对象组织，0=租户级")
    @TableField(value = "org_id")
    private Long orgId;

    @ApiModelProperty(value = "组织名称")
    @TableField(value = "org_name")
    private String orgName;

    @ApiModelProperty(value = "规则名称")
    @TableField(value = "rule_name")
    private String ruleName;

    @ApiModelProperty(value = "计费模式：MINUTE 按分钟 / SEAT 按坐席 / MONTHLY 包月 / MINUTE_SEAT 分钟+坐席")
    @TableField(value = "billing_mode")
    private String billingMode;

    @ApiModelProperty(value = "计费切片步长（秒），一期 6")
    @TableField(value = "bill_step_sec")
    private Integer billStepSec;

    @ApiModelProperty(value = "元/分钟")
    @TableField(value = "unit_price")
    private BigDecimal unitPrice;

    @ApiModelProperty(value = "元/坐席/月")
    @TableField(value = "seat_price")
    private BigDecimal seatPrice;

    @ApiModelProperty(value = "包月费")
    @TableField(value = "monthly_fee")
    private BigDecimal monthlyFee;

    @ApiModelProperty(value = "每月赠送分钟")
    @TableField(value = "free_minutes")
    private Integer freeMinutes;

    @ApiModelProperty(value = "最低计费时长（秒），仅接通话单")
    @TableField(value = "min_bill_sec")
    private Integer minBillSec;

    @ApiModelProperty(value = "单次最低消费")
    @TableField(value = "min_charge")
    private BigDecimal minCharge;

    @ApiModelProperty(value = "出账周期")
    @TableField(value = "billing_cycle")
    private String billingCycle;

    @ApiModelProperty(value = "跨时段：SPLIT分片/FIRST起始定档")
    @TableField(value = "cross_period")
    private String crossPeriod;

    @ApiModelProperty(value = "优先级，大者优先")
    @TableField(value = "priority")
    private Integer priority;

    @ApiModelProperty(value = "状态：1生效 0停用")
    @TableField(value = "status")
    private Integer status;

    @ApiModelProperty(value = "生效开始日期")
    @TableField(value = "effective_from")
    private Date effectiveFrom;

    @ApiModelProperty(value = "生效结束日期")
    @TableField(value = "effective_to")
    private Date effectiveTo;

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
