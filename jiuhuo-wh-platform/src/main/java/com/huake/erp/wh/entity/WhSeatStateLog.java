package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.Date;

/**
 * 坐席状态变更流水，用于工时与报表
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName("wh_seat_state_log")
@ApiModel("坐席状态流水")
public class WhSeatStateLog {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long seatId;

    private String fromState;

    private String toState;

    @ApiModelProperty("上一状态持续秒数")
    private Integer durationSec;

    private String reason;

    @ApiModelProperty("SEAT坐席操作/SYSTEM超时/SUPERVISOR强切")
    private String source;

    private Long operatorId;

    private Date changeTime;

    private Integer deleteFlag;

    private Long tenantId;
}
