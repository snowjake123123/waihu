package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import java.util.Date;

/**
 * 主管关注列表
 * @author mcf
 */
@Data
@TableName("wh_attention_list")
@ApiModel("主管关注列表")
public class WhAttentionList {
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    private Long callRecordId;
    private Integer totalScore;
    private String scoreJson;
    private String status;
    private String conclusion;
    private Long processorId;
    private Date processTime;
    private Date createTime;

    @TableLogic
    @TableField(value = "delete_flag")
    private Integer deleteFlag;

    @TableField(value = "tenant_id")
    private Long tenantId;
}
