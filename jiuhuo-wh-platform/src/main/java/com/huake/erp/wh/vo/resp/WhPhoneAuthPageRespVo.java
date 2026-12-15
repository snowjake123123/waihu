package com.huake.erp.wh.vo.resp;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 电话授权分页响应
 *
 * @author mcf
 * @since 2026-11-13
 */
@Data
@ApiModel(value = "WhPhoneAuthPageRespVo", description = "电话授权分页响应")
public class WhPhoneAuthPageRespVo {

    @ApiModelProperty(value = "主键id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @ApiModelProperty(value = "员工用户id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    @ApiModelProperty(value = "员工姓名")
    private String userName;

    @ApiModelProperty(value = "租户id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long tenantId;

    @ApiModelProperty(value = "组织id，0=租户级")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orgId;

    @ApiModelProperty(value = "组织名称")
    private String orgName;

    @ApiModelProperty(value = "绑定应用id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long appId;

    @ApiModelProperty(value = "应用名称")
    private String appName;

    @ApiModelProperty(value = "部门id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    @ApiModelProperty(value = "部门名称")
    private String deptName;

    @ApiModelProperty(value = "外显手机号")
    private String displayPhone;

    @ApiModelProperty(value = "授权状态：1启用 0停用")
    private Integer authStatus;

    @ApiModelProperty(value = "授权时间")
    private Date authTime;

    @ApiModelProperty(value = "本月通话次数")
    private Integer monthCallCount;

    @ApiModelProperty(value = "本月接通次数")
    private Integer monthConnectedCount;

    @ApiModelProperty(value = "本月话费合计（元）")
    private BigDecimal monthFee;

    @ApiModelProperty(value = "备注")
    private String remark;
}
