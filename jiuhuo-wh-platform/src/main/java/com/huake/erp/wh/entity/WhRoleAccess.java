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
 * 角色访问授权（角色级开关）
 * <p>
 * 外呼平台把「谁能进运营后台」「谁能进企业管理」从硬编码角色名收敛为可配置：
 * 先在角色上打开开关，再在角色下勾选具体用户。
 *
 * @author mcf
 * @since 2026-11-26
 */
@Data
@TableName(value = "wh_role_access")
@ApiModel(value = "WhRoleAccess", description = "外呼平台角色访问授权")
public class WhRoleAccess {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "租户id")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "ERP 角色id")
    @TableField(value = "role_id")
    private Long roleId;

    @ApiModelProperty(value = "角色编码")
    @TableField(value = "role_code")
    private String roleCode;

    @ApiModelProperty(value = "角色名称")
    @TableField(value = "role_name")
    private String roleName;

    @ApiModelProperty(value = "角色所属组织id")
    @TableField(value = "org_id")
    private Long orgId;

    @ApiModelProperty(value = "角色所属组织名称")
    @TableField(value = "org_name")
    private String orgName;

    @ApiModelProperty(value = "1=允许登录运营平台")
    @TableField(value = "platform_flag")
    private Integer platformFlag;

    @ApiModelProperty(value = "1=允许进入企业管理")
    @TableField(value = "tenant_flag")
    private Integer tenantFlag;

    @ApiModelProperty(value = "角色数据范围：ALL 全部 / ORG 本组织 / SELF 仅自己")
    @TableField(value = "data_scope")
    private String dataScope;

    @ApiModelProperty(value = "备注")
    @TableField(value = "remark")
    private String remark;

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
