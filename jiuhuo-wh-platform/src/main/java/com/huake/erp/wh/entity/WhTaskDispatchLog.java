package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.Date;

/**
 * 任务分配与状态流转日志
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName("wh_task_dispatch_log")
@ApiModel("任务分配日志")
public class WhTaskDispatchLog {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long taskId;

    private Long customerId;

    @ApiModelProperty("ASSIGN/PICK/RETRY/PAUSE/RESUME/CLOSE")
    private String action;

    private String fromStatus;

    private String toStatus;

    private Long userId;

    private String userName;

    private String reason;

    @ApiModelProperty("MANUAL/AUTO/SYSTEM")
    private String source;

    private Long operatorId;

    private Date createTime;

    private Integer deleteFlag;

    private Long tenantId;
}
