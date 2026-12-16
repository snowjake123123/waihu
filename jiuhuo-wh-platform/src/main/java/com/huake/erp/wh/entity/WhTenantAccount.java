package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 外呼平台-租户资金账户
 * <p>
 * 计费容错的核心：通话语费从余额扣，余额不足时用信用额度透支，
 * 两者都不足以覆盖的部分记欠费，全过程不影响正在进行的通话。
 *
 * @author mcf
 * @since 2026-12-09
 */
@Data
@TableName(value = "wh_tenant_account")
@ApiModel(value = "WhTenantAccount", description = "外呼平台-租户资金账户")
public class WhTenantAccount {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "租户id")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "租户名称快照")
    @TableField(value = "tenant_name")
    private String tenantName;

    @ApiModelProperty(value = "可用余额（元）")
    @TableField(value = "balance")
    private BigDecimal balance;

    @ApiModelProperty(value = "累计充值（含赠送）")
    @TableField(value = "total_recharge")
    private BigDecimal totalRecharge;

    @ApiModelProperty(value = "累计消费（已出账+未出账）")
    @TableField(value = "total_consumed")
    private BigDecimal totalConsumed;

    @ApiModelProperty(value = "未出账消费（当期已发生未出账）")
    @TableField(value = "unbilled_amount")
    private BigDecimal unbilledAmount;

    @ApiModelProperty(value = "信用额度（元），余额不足时允许透支")
    @TableField(value = "credit_limit")
    private BigDecimal creditLimit;

    @ApiModelProperty(value = "当前欠费合计（元）")
    @TableField(value = "arrears_amount")
    private BigDecimal arrearsAmount;

    @ApiModelProperty(value = "首次欠费时间")
    @TableField(value = "arrears_since")
    private Date arrearsSince;

    @ApiModelProperty(value = "最近结算/出账时间")
    @TableField(value = "last_settle_time")
    private Date lastSettleTime;

    @ApiModelProperty(value = "状态：1正常 2欠费停用（仅限制新外呼，不影响进行中的通话）")
    @TableField(value = "status")
    private Integer status;

    @ApiModelProperty(value = "备注")
    @TableField(value = "remark")
    private String remark;

    @ApiModelProperty(value = "创建人")
    @TableField(value = "create_by")
    private Long createBy;

    @ApiModelProperty(value = "创建人姓名")
    @TableField(value = "create_name")
    private String createName;

    @ApiModelProperty(value = "创建时间")
    @TableField(value = "create_time")
    private Date createTime;

    @ApiModelProperty(value = "更新人")
    @TableField(value = "update_by")
    private Long updateBy;

    @ApiModelProperty(value = "更新时间")
    @TableField(value = "update_time")
    private Date updateTime;

    @ApiModelProperty(value = "删除标记：0正常 1删除")
    @TableField(value = "delete_flag")
    private Integer deleteFlag;
}
