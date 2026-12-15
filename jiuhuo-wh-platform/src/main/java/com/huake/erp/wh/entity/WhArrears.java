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
 * 外呼平台-欠费流水
 * <p>
 * 一条通话一条记录：结算时余额与信用额度不足以覆盖的差额记在这里，
 * 后续充值或运营手工核销时按这笔明细结清，通话本身不因欠费中断。
 *
 * @author mcf
 * @since 2026-12-09
 */
@Data
@TableName(value = "wh_arrears")
@ApiModel(value = "WhArrears", description = "外呼平台-欠费流水")
public class WhArrears {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "租户id")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "租户名称快照")
    @TableField(value = "tenant_name")
    private String tenantName;

    @ApiModelProperty(value = "组织id，0=租户级")
    @TableField(value = "org_id")
    private Long orgId;

    @ApiModelProperty(value = "通话记录id")
    @TableField(value = "call_record_id")
    private Long callRecordId;

    @ApiModelProperty(value = "通话流水号")
    @TableField(value = "call_no")
    private String callNo;

    @ApiModelProperty(value = "主叫坐席用户id")
    @TableField(value = "caller_user_id")
    private Long callerUserId;

    @ApiModelProperty(value = "主叫坐席姓名")
    @TableField(value = "caller_user_name")
    private String callerUserName;

    @ApiModelProperty(value = "账期 yyyy-MM")
    @TableField(value = "period")
    private String period;

    @ApiModelProperty(value = "欠费金额（元）")
    @TableField(value = "amount")
    private BigDecimal amount;

    @ApiModelProperty(value = "已补缴金额（元）")
    @TableField(value = "paid_amount")
    private BigDecimal paidAmount;

    @ApiModelProperty(value = "状态：UNPAID 未结清 / PAID 已结清")
    @TableField(value = "status")
    private String status;

    @ApiModelProperty(value = "来源：CALL 通话欠费 / MANUAL 手工调整")
    @TableField(value = "source")
    private String source;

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
    @TableField(value = "delete_flag")
    private Integer deleteFlag;
}
