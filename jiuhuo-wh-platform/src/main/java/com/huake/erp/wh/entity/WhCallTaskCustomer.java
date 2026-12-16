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
    /** 分配给的坐席id，空=未分配 */
    private Long assignUserId;
    /** 坐席姓名快照 */
    private String assignUserName;
    /** 分配时间 */
    private Date assignTime;
    /** 已尝试次数（含首次） */
    private Integer attemptCount;
    /** 最近一次拨打时间 */
    private Date lastAttemptTime;
    /** 下次可重试时间，空=不重试 */
    private Date nextRetryTime;
    private Long callRecordId;
    private String failReason;
    /** 失败码：NO_ANSWER/BUSY/INVALID/REJECT/LINE_ERROR */
    private String failCode;
    /** 领取锁持有坐席，防并发重复派单 */
    private Long lockBy;
    /** 加锁时间，超时自动释放 */
    private Date lockTime;
}
