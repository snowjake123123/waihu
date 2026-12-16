package com.huake.erp.wh.vo.req;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.Date;

/**
 * 后处理运维队列查询请求
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@ApiModel(value = "WhPostcallPageReqVo", description = "后处理运维队列查询请求")
public class WhPostcallPageReqVo {

    @ApiModelProperty(value = "租户id，平台端可指定")
    private Long tenantId;

    @ApiModelProperty(value = "阶段：ASR/SUMMARY/ERP_WRITEBACK")
    private String stage;

    @ApiModelProperty(value = "状态：PENDING/RUNNING/SUCCESS/FAILED/SKIPPED/DEAD")
    private String status;

    @ApiModelProperty(value = "错误码")
    private String errorCode;

    @ApiModelProperty(value = "通话编号/被叫号码关键字")
    private String keyword;

    @ApiModelProperty(value = "创建开始时间")
    private Date startTime;

    @ApiModelProperty(value = "创建结束时间")
    private Date endTime;

    @ApiModelProperty(value = "只看失败与死信（默认 false）")
    private Boolean onlyFailed = Boolean.FALSE;

    @ApiModelProperty(value = "页码")
    private Integer pageNum = 1;

    @ApiModelProperty(value = "每页条数")
    private Integer pageSize = 20;
}
