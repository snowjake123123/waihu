package com.huake.erp.user.vo.resp;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;

/**
 * 当前登录用户角色（外呼平台独立服务精简版）
 *
 * @author mcf
 * @since 2026-11-20
 */
@Getter
@Setter
@ToString
@ApiModel(value = "CurrUserRoleRespVo", description = "当前登录用户角色")
public class CurrUserRoleRespVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @ApiModelProperty("角色id")
    private Long roleId;

    @ApiModelProperty("角色名称")
    private String roleName;

    @ApiModelProperty("角色编码")
    private String roleCode;

    /**
     * 角色类型：1 租户超级管理员 2 组织总经理 3 普通角色
     */
    @ApiModelProperty("角色类型")
    private Integer roleType;

    @ApiModelProperty("组织id")
    private Long orgId;
}
