package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 转写稿
 * @author mcf
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_transcript")
@ApiModel("转写稿")
public class WhTranscript extends BaseModel {
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    private Long callRecordId;
    private String status;
    private String fullText;
    private String speakerLabel;
    private String asrProvider;
    private String taskRef;
    private Integer retryCount;
    private String lastError;
}
