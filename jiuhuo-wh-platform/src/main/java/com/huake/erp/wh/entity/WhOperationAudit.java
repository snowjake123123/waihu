package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 外呼操作审计日志
 * 对应需求「权限与合规」：超级管理员调听、抽查、导出需留操作日志
 *
 * @author mcf
 * @since 2026-11-14
 */
@Data
@TableName("wh_operation_audit")
@ApiModel("外呼操作审计日志")
public class WhOperationAudit implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @ApiModelProperty(value = "主键id")
    private Long id;

    @ApiModelProperty(value = "业务类型：PLAY_RECORDING/EXPORT/CLAIM/IGNORE_CLAIM")
    @TableField(value = "biz_type")
    private String bizType;

    @ApiModelProperty(value = "业务id")
    @TableField(value = "biz_id")
    private Long bizId;

    @ApiModelProperty(value = "操作人id")
    @TableField(value = "operator_id")
    private Long operatorId;

    @ApiModelProperty(value = "操作人姓名")
    @TableField(value = "operator_name")
    private String operatorName;

    @ApiModelProperty(value = "操作详情")
    @TableField(value = "action_detail")
    private String actionDetail;

    @ApiModelProperty(value = "操作时间")
    @TableField(value = "operate_time")
    private Date operateTime;
}
