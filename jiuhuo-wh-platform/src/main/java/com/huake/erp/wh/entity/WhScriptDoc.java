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
 * 话术文档
 * <p>
 * 电销团队话术沉淀：按场景分类，通话过程中可快捷查看。
 * 与知识文档（wh_knowledge_doc）分开存放，避免话术的「适用场景 / 版本号 / 启停状态」
 * 污染需求池回填的知识条目。
 *
 * @author mcf
 * @since 2026-12-10
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_script_doc")
@ApiModel("话术文档")
public class WhScriptDoc extends BaseModel {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("文档名称")
    private String docName;

    @ApiModelProperty("开场白/内容摘要")
    private String summary;

    @ApiModelProperty("适用场景")
    private String scene;

    @ApiModelProperty("版本号，形如 v3.2")
    private String version;

    @ApiModelProperty("话术正文")
    private String content;

    @ApiModelProperty("状态：ENABLED 启用 / DRAFT 草稿")
    private String status;

    @ApiModelProperty("更新人姓名快照")
    private String updateByName;
}
