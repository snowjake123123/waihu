package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.Date;

/**
 * 外呼平台管理端白名单
 * <p>
 * 管理端承载平台运营能力（云账号、应用坐席、计费账单、跨租户授权），
 * 默认对所有登录用户可见会带来越权风险，这里以白名单方式收敛可见范围。
 *
 * @author mcf
 * @since 2026-11-24
 */
@Data
@TableName(value = "wh_platform_admin")
@ApiModel(value = "WhPlatformAdmin", description = "外呼平台管理端白名单")
public class WhPlatformAdmin {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "平台运营人员用户id")
    @TableField(value = "user_id")
    private Long userId;

    @ApiModelProperty(value = "姓名")
    @TableField(value = "user_name")
    private String userName;

    @ApiModelProperty(value = "所属租户id")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "备注")
    @TableField(value = "remark")
    private String remark;

    @ApiModelProperty(value = "创建时间")
    @TableField(value = "create_time")
    private Date createTime;

    @ApiModelProperty(value = "更新时间")
    @TableField(value = "update_time")
    private Date updateTime;

    @ApiModelProperty(value = "删除标记：0正常 1删除")
    @TableLogic
    @TableField(value = "delete_flag")
    private Integer deleteFlag;
}
