package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 线路拨测明细
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName(value = "wh_line_probe")
@ApiModel(value = "WhLineProbe", description = "线路拨测明细")
public class WhLineProbe {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "线路id")
    private Long lineId;

    @ApiModelProperty(value = "拨测编号")
    private String probeNo;

    @ApiModelProperty(value = "拨测类型：TCP/HTTP/TEST_CALL")
    private String probeType;

    @ApiModelProperty(value = "触发方式：MANUAL/SCHEDULE/CALLBACK")
    private String triggerType;

    @ApiModelProperty(value = "探测目标")
    private String target;

    @ApiModelProperty(value = "结果：SUCCESS/FAIL")
    private String result;

    @ApiModelProperty(value = "耗时ms")
    private Integer rttMs;

    @ApiModelProperty(value = "失败码")
    private String errorCode;

    @ApiModelProperty(value = "失败原因")
    private String errorMsg;

    @ApiModelProperty(value = "试呼成本（元）")
    private BigDecimal cost;

    @ApiModelProperty(value = "操作人")
    private Long operatorId;

    @ApiModelProperty(value = "操作人姓名")
    private String operatorName;

    @ApiModelProperty(value = "拨测时间")
    private Date probeTime;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "删除标记：0正常 1删除")
    @TableLogic
    private Integer deleteFlag;
}
