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
 * 外呼任务（批次）
 * @author mcf
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_call_task")
@ApiModel("外呼任务")
public class WhCallTask extends BaseModel {
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    private String taskNo;
    private String taskName;
    private String sourceType;
    private Integer totalCount;
    private Integer calledCount;
    private Integer connectedCount;
    private Long ownerUserId;
    private String ownerUserName;
    private Long ownerOrgId;
    /** 任务指定线路 */
    private Long lineId;
    /** 任务指定主备组 */
    private Long lineGroupId;
    private Date planTime;
    private String status;
    /** 分配模式：MANUAL 手工 / AUTO 自动 / CLAIM 抢单 */
    private String assignMode;
    /** 自动分配策略：ROUND_ROBIN / LOAD_BALANCE / SKILL */
    private String assignStrategy;
    /** SKILL 策略使用的技能组；空=按名单来源匹配 */
    private Long skillGroupId;
    /** 单条名单最大重试次数，0=不重试 */
    private Integer retryMax;
    /** 重试间隔（秒） */
    private Integer retryIntervalSec;
    /** 仅对未接通重试：1 是 / 0 包含全部失败 */
    private Integer retryOnlyUnreached;
    /** 最近暂停时间 */
    private Date pausedTime;
    /** 暂停原因 */
    private String pauseReason;
    /** 下次可派单时间（限流/冷却） */
    private Date nextDispatchTime;
    /** 待拨数（不含待重试） */
    private Integer pendingCount;
    /** 未接通数 */
    private Integer unreachedCount;
    /** 待重试数 */
    private Integer retryPendingCount;
    /** 乐观锁版本 */
    private Integer version;
    private String remark;
    /** 导入名单时自动剔除命中「受限电话」的号码：1 是 / 0 否 */
    private Integer removeRestricted;
    /** 导入名单时按号码去重、保留最新联系人：1 是 / 0 否 */
    private Integer dedupeByPhone;
}
