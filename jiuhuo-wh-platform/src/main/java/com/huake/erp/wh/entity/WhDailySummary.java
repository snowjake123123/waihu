package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 外呼日小结
 * 对应需求 F5：通话结束自动生成小结，以天为单位聚合
 *
 * @author mcf
 * @since 2026-11-14
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_daily_summary")
@ApiModel("外呼日小结")
public class WhDailySummary extends BaseModel {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @ApiModelProperty(value = "主键id")
    private Long id;

    @ApiModelProperty(value = "小结日期")
    private Date summaryDate;

    @ApiModelProperty(value = "主叫人id")
    private Long callerUserId;

    @ApiModelProperty(value = "主叫人姓名")
    private String callerUserName;

    @ApiModelProperty(value = "当日通话总数")
    private Integer callCount;

    @ApiModelProperty(value = "当日接通数")
    private Integer connectedCount;

    @ApiModelProperty(value = "当日总时长（秒）")
    private Integer durationTotal;

    @ApiModelProperty(value = "当日话费合计")
    private BigDecimal feeTotal;

    @ApiModelProperty(value = "日小结全文")
    private String summaryText;

    @ApiModelProperty(value = "状态：DRAFT/CONFIRMED/WRITTEN")
    private String status;
}
