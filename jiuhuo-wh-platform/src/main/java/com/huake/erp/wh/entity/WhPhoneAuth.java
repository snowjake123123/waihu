package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 外呼电话授权表
 *
 * @author mcf
 * @since 2026-11-13
 */
@Getter
@Setter
@ToString
@EqualsAndHashCode(callSuper = true)
@TableName(value = "wh_phone_auth")
@ApiModel(value = "WhPhoneAuth", description = "外呼电话授权")
public class WhPhoneAuth extends BaseModel {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "员工用户id")
    @TableField(value = "user_id")
    private Long userId;

    @ApiModelProperty(value = "员工姓名")
    @TableField(value = "user_name")
    private String userName;

    @ApiModelProperty(value = "部门id")
    @TableField(value = "dept_id")
    private Long deptId;

    @ApiModelProperty(value = "部门名称")
    @TableField(value = "dept_name")
    private String deptName;

    @ApiModelProperty(value = "组织id，0=租户级")
    @TableField(value = "org_id")
    private Long orgId;

    @ApiModelProperty(value = "组织名称")
    @TableField(value = "org_name")
    private String orgName;

    @ApiModelProperty(value = "绑定应用id（wh_platform_app.id）")
    @TableField(value = "app_id")
    private Long appId;

    @ApiModelProperty(value = "应用名称快照")
    @TableField(value = "app_name")
    private String appName;

    @ApiModelProperty(value = "关联坐席id，可空")
    @TableField(value = "seat_id")
    private Long seatId;

    @ApiModelProperty(value = "外显手机号")
    @TableField(value = "display_phone")
    private String displayPhone;

    @ApiModelProperty(value = "授权状态：1启用 0停用")
    @TableField(value = "auth_status")
    private Integer authStatus;

    @ApiModelProperty(value = "授权时间")
    @TableField(value = "auth_time")
    private Date authTime;

    @ApiModelProperty(value = "本月通话次数")
    @TableField(value = "month_call_count")
    private Integer monthCallCount;

    @ApiModelProperty(value = "本月话费合计（元）")
    @TableField(value = "month_fee")
    private BigDecimal monthFee;

    @ApiModelProperty(value = "备注")
    @TableField(value = "remark")
    private String remark;
}
