package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.Date;

/**
 * 线路主备组与切换策略
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName(value = "wh_line_group")
@ApiModel(value = "WhLineGroup", description = "线路主备组")
public class WhLineGroup {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "组编码")
    private String groupCode;

    @ApiModelProperty(value = "组名称")
    private String groupName;

    @ApiModelProperty(value = "归属租户，0=平台通用")
    private Long tenantId;

    @ApiModelProperty(value = "归属组织")
    private Long orgId;

    @ApiModelProperty(value = "当前生效线路（主）")
    private Long activeLineId;

    @ApiModelProperty(value = "选路策略：PRIORITY/WEIGHTED/ROUND_ROBIN")
    private String selectMode;

    @ApiModelProperty(value = "故障切换：AUTO/MANUAL")
    private String failoverMode;

    @ApiModelProperty(value = "回切：AUTO/MANUAL")
    private String failbackMode;

    @ApiModelProperty(value = "连续失败次数阈值")
    private Integer failThreshold;

    @ApiModelProperty(value = "连续成功次数阈值")
    private Integer recoverThreshold;

    @ApiModelProperty(value = "回切前需稳定时长（秒）")
    private Integer recoverStableSec;

    @ApiModelProperty(value = "两次切换最小间隔（秒）")
    private Integer switchCooldownSec;

    @ApiModelProperty(value = "最近一次切换时间")
    private Date lastSwitchTime;

    @ApiModelProperty(value = "状态：1启用 0停用")
    private Integer status;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "创建人")
    private Long createBy;

    @ApiModelProperty(value = "创建时间")
    private Date createTime;

    @ApiModelProperty(value = "更新人")
    private Long updateBy;

    @ApiModelProperty(value = "更新时间")
    private Date updateTime;

    @ApiModelProperty(value = "删除标记：0正常 1删除")
    @TableLogic
    private Integer deleteFlag;
}
