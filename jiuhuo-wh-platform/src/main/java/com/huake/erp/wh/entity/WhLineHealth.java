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
 * 线路健康状态快照（1 条/线路）
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName(value = "wh_line_health")
@ApiModel(value = "WhLineHealth", description = "线路健康状态快照")
public class WhLineHealth {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "线路id")
    private Long lineId;

    @ApiModelProperty(value = "状态：UNKNOWN/HEALTHY/DEGRADED/OFFLINE/RECOVERING")
    private String state;

    @ApiModelProperty(value = "窗口内成功次数")
    private Integer successCount;

    @ApiModelProperty(value = "窗口内失败次数")
    private Integer failCount;

    @ApiModelProperty(value = "连续失败次数")
    private Integer consecutiveFail;

    @ApiModelProperty(value = "连续成功次数")
    private Integer consecutiveSuccess;

    @ApiModelProperty(value = "窗口失败率%")
    private BigDecimal failRate;

    @ApiModelProperty(value = "平均探测耗时ms")
    private Integer avgRttMs;

    @ApiModelProperty(value = "最近拨测时间")
    private Date lastProbeTime;

    @ApiModelProperty(value = "最近成功时间")
    private Date lastSuccessTime;

    @ApiModelProperty(value = "最近失败时间")
    private Date lastFailTime;

    @ApiModelProperty(value = "最近失败码")
    private String lastErrorCode;

    @ApiModelProperty(value = "最近失败原因")
    private String lastErrorMsg;

    @ApiModelProperty(value = "当前并发占用")
    private Integer concurrencyUsed;

    @ApiModelProperty(value = "状态变更时间")
    private Date stateChangeTime;

    @ApiModelProperty(value = "更新时间")
    private Date updateTime;
}
