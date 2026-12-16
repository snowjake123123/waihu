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
 * 后处理执行明细（每次执行一行，排障用）
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName("wh_postcall_attempt")
@ApiModel("后处理执行明细")
public class WhPostcallAttempt implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @ApiModelProperty(value = "主键id")
    private Long id;

    @ApiModelProperty(value = "任务id")
    @TableField(value = "task_id")
    private Long taskId;

    @ApiModelProperty(value = "阶段")
    @TableField(value = "stage")
    private String stage;

    @ApiModelProperty(value = "第几次执行，从 1 开始")
    @TableField(value = "attempt_no")
    private Integer attemptNo;

    @ApiModelProperty(value = "SUCCESS/FAILED")
    @TableField(value = "status")
    private String status;

    @ApiModelProperty(value = "错误码")
    @TableField(value = "error_code")
    private String errorCode;

    @ApiModelProperty(value = "错误详情")
    @TableField(value = "error_msg")
    private String errorMsg;

    @ApiModelProperty(value = "耗时ms")
    @TableField(value = "duration_ms")
    private Integer durationMs;

    @ApiModelProperty(value = "执行节点/线程")
    @TableField(value = "executor")
    private String executor;

    @ApiModelProperty(value = "创建时间")
    @TableField(value = "create_time")
    private Date createTime;

    @ApiModelProperty(value = "租户id")
    @TableField(value = "tenant_id")
    private Long tenantId;
}
