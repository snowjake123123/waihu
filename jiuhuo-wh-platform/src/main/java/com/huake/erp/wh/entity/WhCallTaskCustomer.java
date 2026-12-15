package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 任务名单明细
 * @author mcf
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_call_task_customer")
@ApiModel("任务名单明细")
public class WhCallTaskCustomer extends BaseModel {
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    private Long taskId;
    private String sourceType;
    private Long sourceId;
    private String customerName;
    private String contactName;
    private String phone;
    private String dialStatus;
    private Long callRecordId;
    private String failReason;
}
