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
 * 线路成本费率（平台成本价，与客户售价 wh_billing_rule 分离）
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName(value = "wh_line_rate")
@ApiModel(value = "WhLineRate", description = "线路成本费率")
public class WhLineRate {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "线路id")
    private Long lineId;

    @ApiModelProperty(value = "适用租户，0=通用")
    private Long tenantId;

    @ApiModelProperty(value = "方向：OUT/IN")
    private String direction;

    @ApiModelProperty(value = "计费单位：SLICE6/CALL")
    private String billUnit;

    @ApiModelProperty(value = "计费切片步长（秒）")
    private Integer billStep;

    @ApiModelProperty(value = "单位成本（元/分钟）")
    private BigDecimal unitPrice;

    @ApiModelProperty(value = "最低计费时长（秒）")
    private Integer minBillSec;

    @ApiModelProperty(value = "单次最低成本（元）")
    private BigDecimal minCharge;

    @ApiModelProperty(value = "跨时段：SPLIT/FIRST")
    private String crossPeriod;

    @ApiModelProperty(value = "优惠时段起 HH:mm")
    private String timeFrom;

    @ApiModelProperty(value = "优惠时段止 HH:mm")
    private String timeTo;

    @ApiModelProperty(value = "生效开始日期")
    private Date effectiveFrom;

    @ApiModelProperty(value = "生效结束日期")
    private Date effectiveTo;

    @ApiModelProperty(value = "优先级，大者优先")
    private Integer priority;

    @ApiModelProperty(value = "状态：1生效 0停用")
    private Integer status;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "创建人")
    private Long createBy;

    @ApiModelProperty(value = "创建时间")
    private Date createTime;

    @ApiModelProperty(value = "更新人")
    private Long updateBy;

    @ApiModelProperty(value = "更新时间")
    private Date updateTime;

    @ApiModelProperty(value = "删除标记：0正常 1删除")
    @TableLogic
    private Integer deleteFlag;
}
