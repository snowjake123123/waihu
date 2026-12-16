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
 * 资金与账单对账结果（一次对账按维度各一行）
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName(value = "wh_reconcile_result")
@ApiModel(value = "WhReconcileResult", description = "对账结果")
public class WhReconcileResult implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "对账号")
    @TableField(value = "reconcile_no")
    private String reconcileNo;

    @ApiModelProperty(value = "账期")
    @TableField(value = "period")
    private String period;

    @ApiModelProperty(value = "对账日期")
    @TableField(value = "reconcile_date")
    private Date reconcileDate;

    @ApiModelProperty(value = "USAGE_BILL/BILL_ACCOUNT/COST_PROFIT/ARREARS_BILL")
    @TableField(value = "dimension")
    private String dimension;

    @ApiModelProperty(value = "参与租户数")
    @TableField(value = "tenants")
    private Integer tenants;

    @ApiModelProperty(value = "差异笔数")
    @TableField(value = "diff_count")
    private Integer diffCount;

    @ApiModelProperty(value = "差异金额")
    @TableField(value = "diff_amount")
    private BigDecimal diffAmount;

    @ApiModelProperty(value = "PASS/PARTIAL/FAIL")
    @TableField(value = "status")
    private String status;

    @ApiModelProperty(value = "差异明细JSON")
    @TableField(value = "detail_json")
    private String detailJson;

    @ApiModelProperty(value = "创建人")
    @TableField(value = "create_by")
    private Long createBy;

    @ApiModelProperty(value = "创建时间")
    @TableField(value = "create_time")
    private Date createTime;

    @ApiModelProperty(value = "租户id")
    @TableField(value = "tenant_id")
    private Long tenantId;
}
