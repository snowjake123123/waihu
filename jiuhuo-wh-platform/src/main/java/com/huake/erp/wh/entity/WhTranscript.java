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
    /** 来源：MANUAL 手工导入 / AUTO_PIPELINE 后处理流水线 */
    private String source;
    /** 转写版本，重新识别自增，供小结判定输入是否变化 */
    private Integer transcriptVersion;
    private String taskRef;
    private Integer retryCount;
    private String lastError;
}
