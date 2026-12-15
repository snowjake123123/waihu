package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 外呼电话跟进写入日志
 * 对应需求 F5：以「电话」跟进方式自动写入对应档案的跟进记录
 *
 * @author mcf
 * @since 2026-11-14
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_followup_log")
@ApiModel("外呼电话跟进写入日志")
public class WhFollowupLog extends BaseModel {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @ApiModelProperty(value = "主键id")
    private Long id;

    @ApiModelProperty(value = "来源通话id")
    private Long callRecordId;

    @ApiModelProperty(value = "小结编码")
    private String summaryCode;

    @ApiModelProperty(value = "档案归属")
    private String targetType;

    @ApiModelProperty(value = "档案id")
    private Long targetId;

    @ApiModelProperty(value = "写入跟进记录的内容")
    private String followupContent;

    @ApiModelProperty(value = "跟进方式，固定为电话")
    private String followupType;

    @ApiModelProperty(value = "写入状态：SUCCESS/FAILED")
    private String status;

    @ApiModelProperty(value = "失败原因")
    private String failReason;

    @ApiModelProperty(value = "操作人id")
    private Long operatorId;

    @ApiModelProperty(value = "操作人姓名")
    private String operatorName;
}
