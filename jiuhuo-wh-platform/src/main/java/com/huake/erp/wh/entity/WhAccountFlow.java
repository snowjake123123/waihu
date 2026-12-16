package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 账户资金流水（余额唯一权威来源）
 *
 * <p>{@code wh_tenant_account.balance} 只是缓存，权威值是本表累计；
 * 任何余额变更必须同事务写一条流水。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName(value = "wh_account_flow")
@ApiModel(value = "WhAccountFlow", description = "账户资金流水")
public class WhAccountFlow implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "流水号")
    @TableField(value = "flow_no")
    private String flowNo;

    @ApiModelProperty(value = "租户id")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "组织id")
    @TableField(value = "org_id")
    private Long orgId;

    @ApiModelProperty(value = "RECHARGE/CONSUME/ADJUST/REFUND/ARREARS_PAY/GIFT")
    @TableField(value = "flow_type")
    private String flowType;

    @ApiModelProperty(value = "1入账 -1出账")
    @TableField(value = "direction")
    private Integer direction;

    @ApiModelProperty(value = "发生额（正数）")
    @TableField(value = "amount")
    private BigDecimal amount;

    @ApiModelProperty(value = "发生前余额")
    @TableField(value = "balance_before")
    private BigDecimal balanceBefore;

    @ApiModelProperty(value = "发生后余额")
    @TableField(value = "balance_after")
    private BigDecimal balanceAfter;

    @ApiModelProperty(value = "关联业务：RECHARGE/CALL/INVOICE/ARREARS/INIT")
    @TableField(value = "biz_type")
    private String bizType;

    @ApiModelProperty(value = "关联业务id")
    @TableField(value = "biz_id")
    private Long bizId;

    @ApiModelProperty(value = "关联单号")
    @TableField(value = "biz_no")
    private String bizNo;

    @ApiModelProperty(value = "所属账期 yyyy-MM")
    @TableField(value = "period")
    private String period;

    @ApiModelProperty(value = "备注")
    @TableField(value = "remark")
    private String remark;

    @ApiModelProperty(value = "操作人")
    @TableField(value = "operator_id")
    private Long operatorId;

    @ApiModelProperty(value = "创建时间")
    @TableField(value = "create_time")
    private Date createTime;
}
