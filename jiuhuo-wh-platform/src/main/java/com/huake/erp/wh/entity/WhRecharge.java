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
 * 租户充值流水
 *
 * <p>{@code order_no} 是幂等键：同一外部支付单号重复确认到账只生效一次。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName(value = "wh_recharge")
@ApiModel(value = "WhRecharge", description = "租户充值流水")
public class WhRecharge {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "充值单号")
    @TableField(value = "recharge_no")
    private String rechargeNo;

    @ApiModelProperty(value = "外部支付单号/银行流水号（幂等键）")
    @TableField(value = "order_no")
    private String orderNo;

    @ApiModelProperty(value = "充值租户")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "租户名称")
    @TableField(value = "tenant_name")
    private String tenantName;

    @ApiModelProperty(value = "归属组织，0=租户级")
    @TableField(value = "org_id")
    private Long orgId;

    @ApiModelProperty(value = "充值金额（元）")
    @TableField(value = "amount")
    private BigDecimal amount;

    @ApiModelProperty(value = "赠送金额（元），不计入开票额")
    @TableField(value = "gift_amount")
    private BigDecimal giftAmount;

    @ApiModelProperty(value = "渠道：BANK/ALIPAY/WECHAT/OFFLINE")
    @TableField(value = "channel")
    private String channel;

    @ApiModelProperty(value = "UNPAID/PAID/FAILED/REFUND")
    @TableField(value = "pay_status")
    private String payStatus;

    @ApiModelProperty(value = "到账时间")
    @TableField(value = "pay_time")
    private Date payTime;

    @ApiModelProperty(value = "渠道交易号")
    @TableField(value = "transaction_no")
    private String transactionNo;

    @ApiModelProperty(value = "充值前余额")
    @TableField(value = "balance_before")
    private BigDecimal balanceBefore;

    @ApiModelProperty(value = "充值后余额")
    @TableField(value = "balance_after")
    private BigDecimal balanceAfter;

    @ApiModelProperty(value = "已开票申请id")
    @TableField(value = "invoice_apply_id")
    private Long invoiceApplyId;

    @ApiModelProperty(value = "回单/凭证附件")
    @TableField(value = "voucher_url")
    private String voucherUrl;

    @ApiModelProperty(value = "备注")
    @TableField(value = "remark")
    private String remark;

    @ApiModelProperty(value = "确认到账操作人")
    @TableField(value = "operator_id")
    private Long operatorId;

    @ApiModelProperty(value = "确认到账操作人姓名")
    @TableField(value = "operator_name")
    private String operatorName;

    @ApiModelProperty(value = "创建人")
    @TableField(value = "create_by")
    private Long createBy;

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
