package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 知识文档
 * @author mcf
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_knowledge_doc")
@ApiModel("知识文档")
public class WhKnowledgeDoc extends BaseModel {
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    private String title;
    private String content;
    private String category;
    private String tags;
    private Integer version;
    private String source;
    private Long requirementId;
}
