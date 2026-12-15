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
 * 角色下可访问用户（用户级勾选）
 * <p>
 * 角色开关打开后，只有这里勾选的用户才真正获得运营后台 / 企业管理入口。
 *
 * @author mcf
 * @since 2026-11-26
 */
@Data
@TableName(value = "wh_role_access_user")
@ApiModel(value = "WhRoleAccessUser", description = "外呼平台角色下可访问用户")
public class WhRoleAccessUser {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "租户id")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "ERP 角色id")
    @TableField(value = "role_id")
    private Long roleId;

    @ApiModelProperty(value = "ERP 用户id")
    @TableField(value = "user_id")
    private Long userId;

    @ApiModelProperty(value = "姓名")
    @TableField(value = "user_name")
    private String userName;

    @ApiModelProperty(value = "1=允许登录运营平台")
    @TableField(value = "platform_flag")
    private Integer platformFlag;

    @ApiModelProperty(value = "1=允许进入企业管理")
    @TableField(value = "tenant_flag")
    private Integer tenantFlag;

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
