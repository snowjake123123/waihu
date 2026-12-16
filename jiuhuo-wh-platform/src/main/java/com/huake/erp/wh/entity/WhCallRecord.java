package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 外呼通话记录表
 *
 * @author mcf
 * @since 2026-11-13
 */
@Getter
@Setter
@ToString
@EqualsAndHashCode(callSuper = true)
@TableName(value = "wh_call_record")
@ApiModel(value = "WhCallRecord", description = "外呼通话记录")
public class WhCallRecord extends BaseModel {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "通话编号")
    @TableField(value = "call_no")
    private String callNo;

    @ApiModelProperty(value = "通话时间")
    @TableField(value = "call_time")
    private Date callTime;

    @ApiModelProperty(value = "通话结束时间")
    @TableField(value = "call_end_time")
    private Date callEndTime;

    @ApiModelProperty(value = "接通时间（服务端计时基准，空表示未接通）")
    @TableField(value = "answer_time")
    private Date answerTime;

    @ApiModelProperty(value = "主叫人id")
    @TableField(value = "caller_user_id")
    private Long callerUserId;

    @ApiModelProperty(value = "主叫人姓名")
    @TableField(value = "caller_user_name")
    private String callerUserName;

    @ApiModelProperty(value = "主叫号码")
    @TableField(value = "caller_phone")
    private String callerPhone;

    @ApiModelProperty(value = "主叫人组织ID（部门主管数据范围过滤用）")
    @TableField(value = "caller_org_id")
    private Long callerOrgId;

    @ApiModelProperty(value = "被叫联系人姓名")
    @TableField(value = "callee_name")
    private String calleeName;

    @ApiModelProperty(value = "被叫号码")
    @TableField(value = "callee_phone")
    private String calleePhone;

    @ApiModelProperty(value = "对方公司名称")
    @TableField(value = "target_company")
    private String targetCompany;

    @ApiModelProperty(value = "档案归属：CUSTOMER/SUPPLIER/LOGISTICS/OTHER（历史 CARRIER→LOGISTICS、DEALINGS→OTHER）")
    @TableField(value = "target_type")
    private String targetType;

    @ApiModelProperty(value = "是否已认领：NONE未认领/CLAIMED已认领/IGNORED暂不建档")
    @TableField(value = "claim_status")
    private String claimStatus;

    @ApiModelProperty(value = "未建档时识别到的公司名称")
    @TableField(value = "recognized_company")
    private String recognizedCompany;

    @ApiModelProperty(value = "未建档时识别到的身份线索")
    @TableField(value = "recognized_identity")
    private String recognizedIdentity;

    @ApiModelProperty(value = "识别状态：NONE未识别/DONE已识别")
    @TableField(value = "recognize_status")
    private String recognizeStatus;

    @ApiModelProperty(value = "档案id")
    @TableField(value = "target_id")
    private Long targetId;

    @ApiModelProperty(value = "来源外呼任务id")
    @TableField(value = "task_id")
    private Long taskId;

    @ApiModelProperty(value = "任务名称快照")
    @TableField(value = "task_name")
    private String taskName;

    @ApiModelProperty(value = "通话时长（秒）")
    @TableField(value = "duration_sec")
    private Integer durationSec;

    @ApiModelProperty(value = "录音文件URL")
    @TableField(value = "recording_url")
    private String recordingUrl;

    @ApiModelProperty(value = "录音是否已本地化（ASR 前置，1是）")
    @TableField(value = "recording_local")
    private Integer recordingLocal;

    @ApiModelProperty(value = "录音保存到期日")
    @TableField(value = "recording_expire")
    private Date recordingExpire;

    @ApiModelProperty(value = "录音保存期档位（月）：3/6/12")
    @TableField(value = "retention_months")
    private Integer retentionMonths;

    @ApiModelProperty(value = "转写文本全文")
    @TableField(value = "transcript_text")
    private String transcriptText;

    @ApiModelProperty(value = "转写保存期档位（月）：3/6/12/72")
    @TableField(value = "transcript_retention_months")
    private Integer transcriptRetentionMonths;

    @ApiModelProperty(value = "线路平台类型：MOCK/ALI_CCC/GENERIC_HTTP")
    @TableField(value = "platform_type")
    private String platformType;

    @ApiModelProperty(value = "线路平台侧通话ID（用于CDR回调对账）")
    @TableField(value = "platform_call_id")
    private String platformCallId;

    @ApiModelProperty(value = "通话使用的线路id")
    @TableField(value = "line_id")
    private Long lineId;

    @ApiModelProperty(value = "线路编码快照")
    @TableField(value = "line_code")
    private String lineCode;

    @ApiModelProperty(value = "选路方式：BOUND绑定/GROUP主备/FALLBACK兜底")
    @TableField(value = "route_mode")
    private String routeMode;

    @ApiModelProperty(value = "跟进小结编码")
    @TableField(value = "summary_code")
    private String summaryCode;

    @ApiModelProperty(value = "跟进小结内容")
    @TableField(value = "summary_text")
    private String summaryText;

    @ApiModelProperty(value = "后处理聚合状态：NONE/PENDING/RUNNING/PARTIAL/SUCCESS/FAILED/SKIPPED")
    @TableField(value = "postcall_status")
    private String postcallStatus;

    @ApiModelProperty(value = "后处理状态更新时间")
    @TableField(value = "postcall_update_time")
    private Date postcallUpdateTime;

    @ApiModelProperty(value = "本通电话费用（元）")
    @TableField(value = "fee")
    private BigDecimal fee;

    @ApiModelProperty(value = "通话状态：COMPLETED/NO_ANSWER/BUSY/INVALID")
    @TableField(value = "status")
    private String status;

    @ApiModelProperty(value = "备注")
    @TableField(value = "remark")
    private String remark;
}
