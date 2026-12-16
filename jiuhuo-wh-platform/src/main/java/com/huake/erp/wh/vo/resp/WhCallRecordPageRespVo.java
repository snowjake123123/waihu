package com.huake.erp.wh.vo.resp;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 通话记录分页响应
 *
 * @author mcf
 * @since 2026-11-13
 */
@Data
@ApiModel(value = "WhCallRecordPageRespVo", description = "通话记录分页响应")
public class WhCallRecordPageRespVo {

    @ApiModelProperty(value = "主键id")
    private Long id;

    @ApiModelProperty(value = "通话编号")
    private String callNo;

    @ApiModelProperty(value = "通话时间")
    private Date callTime;

    @ApiModelProperty(value = "主叫人姓名")
    private String callerUserName;

    @ApiModelProperty(value = "主叫号码")
    private String callerPhone;

    @ApiModelProperty(value = "被叫联系人姓名")
    private String calleeName;

    @ApiModelProperty(value = "被叫号码")
    private String calleePhone;

    @ApiModelProperty(value = "对方公司名称")
    private String targetCompany;

    @ApiModelProperty(value = "档案归属：CUSTOMER/SUPPLIER/LOGISTICS/OTHER（历史 CARRIER/DEALINGS 读取兼容）")
    private String targetType;

    @ApiModelProperty(value = "通话时长（秒）")
    private Integer durationSec;

    @ApiModelProperty(value = "录音文件URL")
    private String recordingUrl;

    @ApiModelProperty(value = "录音保存到期日")
    private Date recordingExpire;

    @ApiModelProperty(value = "录音是否已过期")
    private Boolean recordingExpired;

    @ApiModelProperty(value = "跟进小结编码")
    private String summaryCode;

    @ApiModelProperty(value = "跟进小结内容")
    private String summaryText;

    @ApiModelProperty(value = "认领状态：NONE/CLAIMED/IGNORED")
    private String claimStatus;

    @ApiModelProperty(value = "未建档识别到的公司名称")
    private String recognizedCompany;

    @ApiModelProperty(value = "转写状态")
    private String transcriptStatus;

    @ApiModelProperty(value = "后处理聚合状态：NONE/PENDING/RUNNING/PARTIAL/SUCCESS/FAILED/SKIPPED")
    private String postcallStatus;

    @ApiModelProperty(value = "费用（元）")
    private BigDecimal fee;

    @ApiModelProperty(value = "通话状态")
    private String status;

    @ApiModelProperty(value = "备注/失败原因")
    private String remark;

    @ApiModelProperty(value = "通话结束时间")
    private Date callEndTime;
}
