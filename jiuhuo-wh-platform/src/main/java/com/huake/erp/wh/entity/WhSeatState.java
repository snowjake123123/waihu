package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.Date;

/**
 * 坐席实时状态（1:1）
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName("wh_seat_state")
@ApiModel("坐席实时状态")
public class WhSeatState {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long seatId;

    @ApiModelProperty("OFFLINE/IDLE/RINGING/TALKING/ACW/BREAK")
    private String state;

    private Date stateTime;

    @ApiModelProperty("当前状态已持续秒数")
    private Integer stateDuration;

    private Long currentCallId;

    private Long currentTaskId;

    @ApiModelProperty("当前并发占用")
    private Integer concurrencyUsed;

    private String breakReason;

    private Date heartbeatTime;

    private String agentIp;

    private String agentVersion;

    private Integer deleteFlag;

    private Long tenantId;

    private Date updateTime;
}
