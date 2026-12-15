package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 问题聚类
 * @author mcf
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_problem_cluster")
@ApiModel("问题聚类")
public class WhProblemCluster extends BaseModel {
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    private String clusterNo;
    private String semanticKey;
    private String title;
    private Integer problemCount;
    private Integer customerCount;
    private String priority;
    private String status;
}
