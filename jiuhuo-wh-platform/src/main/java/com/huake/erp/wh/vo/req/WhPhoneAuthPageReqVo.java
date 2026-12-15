package com.huake.erp.wh.vo.req;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 电话授权分页查询请求
 *
 * @author mcf
 * @since 2026-11-13
 */
@Data
@ApiModel(value = "WhPhoneAuthPageReqVo", description = "电话授权分页查询请求")
public class WhPhoneAuthPageReqVo {

    @ApiModelProperty(value = "员工姓名关键字")
    private String userName;

    @ApiModelProperty(value = "租户id，留空取当前登录租户")
    private Long tenantId;

    @ApiModelProperty(value = "组织id，0 表示租户级（不限组织）")
    private Long orgId;

    @ApiModelProperty(value = "应用id，按应用筛选授权")
    private Long appId;

    @ApiModelProperty(value = "部门id")
    private Long deptId;

    @ApiModelProperty(value = "授权状态：1启用 0停用")
    private Integer authStatus;

    @ApiModelProperty(value = "页码")
    private Integer pageNum = 1;

    @ApiModelProperty(value = "每页条数")
    private Integer pageSize = 10;
}
