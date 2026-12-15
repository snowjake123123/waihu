package com.huake.erp.wh.vo.req;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 电话授权保存请求
 *
 * @author mcf
 * @since 2026-11-13
 */
@Data
@ApiModel(value = "WhPhoneAuthSaveReqVo", description = "电话授权保存请求")
public class WhPhoneAuthSaveReqVo {

    @ApiModelProperty(value = "主键id（编辑时传）")
    private Long id;

    @NotNull(message = "员工id不能为空")
    @ApiModelProperty(value = "员工用户id", required = true)
    private Long userId;

    @NotBlank(message = "员工姓名不能为空")
    @ApiModelProperty(value = "员工姓名", required = true)
    private String userName;

    @ApiModelProperty(value = "部门id")
    private Long deptId;

    @ApiModelProperty(value = "部门名称")
    private String deptName;

    @ApiModelProperty(value = "租户id，留空取当前登录租户；跨租户授权时由管理端传入")
    private Long tenantId;

    @ApiModelProperty(value = "组织id，0 表示租户级")
    private Long orgId;

    @ApiModelProperty(value = "组织名称")
    private String orgName;

    @ApiModelProperty(value = "绑定应用id（wh_platform_app.id），企业端按应用占用坐席额度")
    private Long appId;

    @ApiModelProperty(value = "应用名称快照")
    private String appName;

    @NotBlank(message = "外显手机号不能为空")
    @ApiModelProperty(value = "外显手机号", required = true)
    private String displayPhone;

    @ApiModelProperty(value = "授权状态：1启用 0停用")
    private Integer authStatus = 1;

    @ApiModelProperty(value = "备注")
    private String remark;
}
