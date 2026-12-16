package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 任务进度快照，供趋势看板
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName("wh_task_progress_snapshot")
@ApiModel("任务进度快照")
public class WhTaskProgressSnapshot {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long taskId;

    private Date snapTime;

    private Integer totalCount;

    private Integer pendingCount;

    private Integer calledCount;

    private Integer connectedCount;

    private Integer unreachedCount;

    private Integer retryPendingCount;

    @ApiModelProperty("接通率%")
    private BigDecimal connectRate;

    private Integer deleteFlag;

    private Long tenantId;
}
