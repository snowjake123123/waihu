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
    private String remark;
    /** 导入名单时自动剔除命中「受限电话」的号码：1 是 / 0 否 */
    private Integer removeRestricted;
    /** 导入名单时按号码去重、保留最新联系人：1 是 / 0 否 */
    private Integer dedupeByPhone;
}
