package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 研发需求条目
 * @author mcf
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_requirement")
@ApiModel("研发需求")
public class WhRequirement extends BaseModel {
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    private String reqNo;
    private String title;
    private String sourceType;
    private Long clusterId;
    private Integer problemCount;
    private Integer customerCount;
    private String priority;
    private Long assigneeUserId;
    private String assigneeUserName;
    private Long assigneeOrgId;
    private String status;
    private String closeReason;
    private Long knowledgeDocId;
}
