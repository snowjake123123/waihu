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
 * 外呼平台-应用（同一云账号下按租户/组织分配，坐席数量与坐席账号相互独立）
 *
 * @author mcf
 * @since 2026-11-20
 */
@Data
@TableName(value = "wh_platform_app")
@ApiModel(value = "WhPlatformApp", description = "外呼平台-应用与坐席配额")
public class WhPlatformApp {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "所属云账号id")
    @TableField(value = "account_id")
    private Long accountId;

    @ApiModelProperty(value = "线路商：TENCENT_TCCC / ALI_CCC / GENERIC_HTTP")
    @TableField(value = "provider")
    private String provider;

    @ApiModelProperty(value = "应用标识：腾讯云SdkAppId / 阿里云实例ID / 网关地址")
    @TableField(value = "app_id")
    private String appId;

    @ApiModelProperty(value = "应用名称")
    @TableField(value = "app_name")
    private String appName;

    @ApiModelProperty(value = "分配给哪个租户")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "组织id，0=租户级")
    @TableField(value = "org_id")
    private Long orgId;

    @ApiModelProperty(value = "组织名称")
    @TableField(value = "org_name")
    private String orgName;

    @ApiModelProperty(value = "坐席数量上限，0=不限")
    @TableField(value = "seat_quota")
    private Integer seatQuota;

    @ApiModelProperty(value = "已用坐席数")
    @TableField(value = "seat_used")
    private Integer seatUsed;

    @ApiModelProperty(value = "坐席号自动生成前缀，如 A")
    @TableField(value = "seat_no_prefix")
    private String seatNoPrefix;

    @ApiModelProperty(value = "1=授权时自动建坐席")
    @TableField(value = "auto_generate_seat")
    private Integer autoGenerateSeat;

    @ApiModelProperty(value = "默认外显号码")
    @TableField(value = "caller")
    private String caller;

    @ApiModelProperty(value = "默认座席账号")
    @TableField(value = "staff_id")
    private String staffId;

    @ApiModelProperty(value = "座席手机号")
    @TableField(value = "staff_mobile")
    private String staffMobile;

    @ApiModelProperty(value = "是否强制手机外呼：1是 0否")
    @TableField(value = "force_use_mobile")
    private Integer forceUseMobile;

    @ApiModelProperty(value = "接口动作")
    @TableField(value = "api_action")
    private String apiAction;

    @ApiModelProperty(value = "接口版本")
    @TableField(value = "api_version")
    private String apiVersion;

    @ApiModelProperty(value = "扩展配置JSON")
    @TableField(value = "extra_json")
    private String extraJson;

    @ApiModelProperty(value = "状态：1启用 0停用")
    @TableField(value = "status")
    private Integer status;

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
