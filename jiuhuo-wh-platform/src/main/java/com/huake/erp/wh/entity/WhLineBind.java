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
 * 线路与坐席/任务/组织的绑定
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName(value = "wh_line_bind")
@ApiModel(value = "WhLineBind", description = "线路绑定关系")
public class WhLineBind {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "绑定类型：SEAT/TASK/ORG")
    private String bindType;

    @ApiModelProperty(value = "坐席id/任务id/组织id")
    private Long bindId;

    @ApiModelProperty(value = "绑定线路，与 groupId 二选一")
    private Long lineId;

    @ApiModelProperty(value = "绑定主备组")
    private Long groupId;

    @ApiModelProperty(value = "是否默认路由：1是 0否")
    private Integer isDefault;

    @ApiModelProperty(value = "租户id")
    private Long tenantId;

    @ApiModelProperty(value = "组织id")
    private Long orgId;

    @ApiModelProperty(value = "创建人")
    private Long createBy;

    @ApiModelProperty(value = "创建时间")
    private Date createTime;

    @ApiModelProperty(value = "删除标记：0正常 1删除")
    @TableLogic
    private Integer deleteFlag;
}
