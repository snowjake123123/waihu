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
 * 客户问题
 * @author mcf
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_customer_problem")
@ApiModel("客户问题")
public class WhCustomerProblem extends BaseModel {
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    private Long callRecordId;
    private Long customerId;
    private String content;
    private String category;
    private String intentLevel;
    private String priority;
    private Date firstAskTime;
    private String confirmStatus;
    private Long confirmUser;
    private Date confirmTime;
    private Integer modified;
    private Long clusterId;
}
