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
 * 线路号码池（DID）
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName(value = "wh_line_number")
@ApiModel(value = "WhLineNumber", description = "线路号码池")
public class WhLineNumber {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "所属线路")
    private Long lineId;

    @ApiModelProperty(value = "外显号码")
    private String phoneNo;

    @ApiModelProperty(value = "号码类型：DID/400/MOBILE")
    private String numberType;

    @ApiModelProperty(value = "区号/归属地编码")
    private String areaCode;

    @ApiModelProperty(value = "是否默认外显：1是 0否")
    private Integer isDefault;

    @ApiModelProperty(value = "专属坐席")
    private Long bindSeatId;

    @ApiModelProperty(value = "该号码并发上限，0=不限")
    private Integer maxConcurrency;

    @ApiModelProperty(value = "状态：1可用 0停用")
    private Integer status;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "创建时间")
    private Date createTime;

    @ApiModelProperty(value = "更新时间")
    private Date updateTime;

    @ApiModelProperty(value = "删除标记：0正常 1删除")
    @TableLogic
    private Integer deleteFlag;
}
