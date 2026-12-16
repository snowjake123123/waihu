package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.Date;

/**
 * 线路状态变更与主备切换审计
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName(value = "wh_line_event")
@ApiModel(value = "WhLineEvent", description = "线路事件与切换审计")
public class WhLineEvent {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "线路id")
    private Long lineId;

    @ApiModelProperty(value = "相关主备组")
    private Long groupId;

    @ApiModelProperty(value = "事件类型：STATE_CHANGE/SWITCH/FAILBACK/ENABLE/DISABLE/RATE_CHANGE")
    private String eventType;

    @ApiModelProperty(value = "变更前状态")
    private String fromState;

    @ApiModelProperty(value = "变更后状态")
    private String toState;

    @ApiModelProperty(value = "切换前主线路")
    private Long fromLineId;

    @ApiModelProperty(value = "切换后主线路")
    private Long toLineId;

    @ApiModelProperty(value = "触发原因")
    private String reason;

    @ApiModelProperty(value = "来源：SYSTEM/MANUAL")
    private String source;

    @ApiModelProperty(value = "操作人")
    private Long operatorId;

    @ApiModelProperty(value = "操作人姓名")
    private String operatorName;

    @ApiModelProperty(value = "事件时间")
    private Date eventTime;

    @ApiModelProperty(value = "租户id")
    private Long tenantId;

    @ApiModelProperty(value = "删除标记：0正常 1删除")
    @TableLogic
    private Integer deleteFlag;
}
