package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.Date;

/**
 * 通话后处理流水线任务（一条通话每个阶段一行）
 *
 * <p>幂等键 {@code (tenant_id, idem_key, delete_flag)}，{@code idem_key = recordId:stage}，
 * 重复回调不会新增任务。执行器只消费本表，进程重启/失败补偿/人工重试都围绕这张表。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Getter
@Setter
@ToString
@EqualsAndHashCode(callSuper = true)
@TableName(value = "wh_postcall_task")
@ApiModel(value = "WhPostcallTask", description = "通话后处理流水线任务")
public class WhPostcallTask extends BaseModel {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "通话记录id")
    @TableField(value = "call_record_id")
    private Long callRecordId;

    @ApiModelProperty(value = "任务编号 PC+yyyyMMdd+序号")
    @TableField(value = "task_no")
    private String taskNo;

    @ApiModelProperty(value = "阶段：ASR/SUMMARY/ERP_WRITEBACK")
    @TableField(value = "stage")
    private String stage;

    @ApiModelProperty(value = "状态：PENDING/RUNNING/SUCCESS/FAILED/SKIPPED/DEAD")
    @TableField(value = "status")
    private String status;

    @ApiModelProperty(value = "已重试次数")
    @TableField(value = "retry_count")
    private Integer retryCount;

    @ApiModelProperty(value = "最大重试次数")
    @TableField(value = "max_retry")
    private Integer maxRetry;

    @ApiModelProperty(value = "下次重试时间")
    @TableField(value = "next_retry_time")
    private Date nextRetryTime;

    @ApiModelProperty(value = "错误码")
    @TableField(value = "error_code")
    private String errorCode;

    @ApiModelProperty(value = "错误详情")
    @TableField(value = "error_msg")
    private String errorMsg;

    @ApiModelProperty(value = "触发来源：CALLBACK/MANUAL/SCHEDULE")
    @TableField(value = "trigger_source")
    private String triggerSource;

    @ApiModelProperty(value = "开始执行时间")
    @TableField(value = "start_time")
    private Date startTime;

    @ApiModelProperty(value = "结束时间")
    @TableField(value = "finish_time")
    private Date finishTime;

    @ApiModelProperty(value = "耗时ms")
    @TableField(value = "duration_ms")
    private Integer durationMs;

    @ApiModelProperty(value = "幂等键 recordId:stage")
    @TableField(value = "idem_key")
    private String idemKey;

    @ApiModelProperty(value = "输入快照JSON")
    @TableField(value = "input_json")
    private String inputJson;

    @ApiModelProperty(value = "输出摘要JSON")
    @TableField(value = "output_json")
    private String outputJson;

    @ApiModelProperty(value = "手动触发人")
    @TableField(value = "operator_id")
    private Long operatorId;
}
