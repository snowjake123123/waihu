package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.util.Date;

/**
 * 通话分析
 * @author mcf
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_call_analysis")
@ApiModel("通话分析")
public class WhCallAnalysis extends BaseModel {
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    private Long callRecordId;
    private String status;
    private String problemsJson;
    private String scoreJson;
    private String answerJson;
    private String confirmedProblems;
    private String confirmedAnswer;
    private Long confirmUser;
    private Date confirmTime;
    private Integer aiDraftMark;
    private Integer retryCount;
    private String lastError;
}
