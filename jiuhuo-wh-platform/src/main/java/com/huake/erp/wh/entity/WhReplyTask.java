package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 回复任务
 * @author mcf
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_reply_task")
@ApiModel("回复任务")
public class WhReplyTask extends BaseModel {
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    private Long callRecordId;
    private Long problemId;
    private Long customerId;
    private String externalUserid;
    private String answerText;
    private String channel;
    private String status;
    private String degradeReason;
    private String msgId;
    private Integer retryCount;
    private String lastError;
}
