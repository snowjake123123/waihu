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
 * 外呼线路（中继）档案
 *
 * <p>一条线路 = 可独立拨号、独立计量、独立停用的逻辑通道，
 * 归属一个 {@code wh_platform_account}，是健康检查与主备切换的最小粒度。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName(value = "wh_line")
@ApiModel(value = "WhLine", description = "外呼线路档案")
public class WhLine {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "线路编码，全局唯一")
    private String lineCode;

    @ApiModelProperty(value = "线路名称")
    private String lineName;

    @ApiModelProperty(value = "类型：CLOUD_API/SIP_TRUNK/GATEWAY")
    private String lineType;

    @ApiModelProperty(value = "线路商")
    private String provider;

    @ApiModelProperty(value = "所属线路商账号")
    private Long accountId;

    @ApiModelProperty(value = "绑定应用")
    private Long appId;

    @ApiModelProperty(value = "主备组")
    private Long groupId;

    @ApiModelProperty(value = "组内角色：PRIMARY/BACKUP")
    private String groupRole;

    @ApiModelProperty(value = "优先级，数值小者优先")
    private Integer priority;

    @ApiModelProperty(value = "加权轮询权重")
    private Integer weight;

    @ApiModelProperty(value = "归属类型：PLATFORM/TENANT")
    private String ownerType;

    @ApiModelProperty(value = "归属租户，0=平台通用")
    private Long tenantId;

    @ApiModelProperty(value = "归属组织，0=租户级")
    private Long orgId;

    @ApiModelProperty(value = "组织名称冗余")
    private String orgName;

    @ApiModelProperty(value = "归属人")
    private Long ownerUserId;

    @ApiModelProperty(value = "归属人姓名冗余")
    private String ownerUserName;

    @ApiModelProperty(value = "并发上限，0=不限")
    private Integer concurrencyLimit;

    @ApiModelProperty(value = "每秒呼叫上限，0=不限")
    private Integer qpsLimit;

    @ApiModelProperty(value = "线路地域/落地城市")
    private String region;

    @ApiModelProperty(value = "能力方向：OUT/IN/BOTH")
    private String direction;

    @ApiModelProperty(value = "协议参数JSON")
    private String protocolJson;

    @ApiModelProperty(value = "状态：1启用 0停用")
    private Integer status;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "创建人")
    private Long createBy;

    @ApiModelProperty(value = "创建人姓名")
    private String createName;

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
