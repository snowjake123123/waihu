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
 * 角色菜单与按钮权限
 * <p>
 * 一个角色在某一端（运营后台 / 企业管理）下被授予的菜单与按钮标识集合。
 *
 * @author mcf
 * @since 2026-11-26
 */
@Data
@TableName(value = "wh_role_permission")
@ApiModel(value = "WhRolePermission", description = "外呼平台角色菜单与按钮权限")
public class WhRolePermission {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "租户id")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "授权端：PLATFORM / TENANT")
    @TableField(value = "scope")
    private String scope;

    @ApiModelProperty(value = "ERP 角色id")
    @TableField(value = "role_id")
    private Long roleId;

    @ApiModelProperty(value = "权限标识：menu.xxx / btn.xxx")
    @TableField(value = "perm_key")
    private String permKey;

    @ApiModelProperty(value = "权限类型：MENU / BUTTON")
    @TableField(value = "perm_type")
    private String permType;

    @ApiModelProperty(value = "创建人")
    @TableField(value = "create_by")
    private Long createBy;

    @ApiModelProperty(value = "创建人姓名")
    @TableField(value = "create_name")
    private String createName;

    @ApiModelProperty(value = "创建时间")
    @TableField(value = "create_time")
    private Date createTime;

    @ApiModelProperty(value = "更新人")
    @TableField(value = "update_by")
    private Long updateBy;

    @ApiModelProperty(value = "更新时间")
    @TableField(value = "update_time")
    private Date updateTime;

    @ApiModelProperty(value = "删除标记：0正常 1删除")
    @TableLogic
    @TableField(value = "delete_flag")
    private Integer deleteFlag;
}
