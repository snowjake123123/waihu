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
 * 外呼平台-云账号（平台运营方维护，可多账号共用给不同租户/组织）
 *
 * <p>不继承 BaseModel：tenant_id 语义为「账号归属的平台运营租户」，
 * 需要与当前登录用户租户解耦，避免自动填充覆盖。</p>
 *
 * @author mcf
 * @since 2026-11-20
 */
@Data
@TableName(value = "wh_platform_account")
@ApiModel(value = "WhPlatformAccount", description = "外呼平台-云账号")
public class WhPlatformAccount {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "所属平台运营租户")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "线路商：TENCENT_TCCC / ALI_CCC / GENERIC_HTTP")
    @TableField(value = "provider")
    private String provider;

    @ApiModelProperty(value = "账号名称")
    @TableField(value = "account_name")
    private String accountName;

    @ApiModelProperty(value = "AccessKey / SecretId")
    @TableField(value = "access_key")
    private String accessKey;

    @ApiModelProperty(value = "AccessSecret / SecretKey")
    @TableField(value = "access_secret")
    private String accessSecret;

    @ApiModelProperty(value = "地域")
    @TableField(value = "region")
    private String region;

    @ApiModelProperty(value = "接口域名")
    @TableField(value = "endpoint")
    private String endpoint;

    @ApiModelProperty(value = "总坐席上限，0=不限")
    @TableField(value = "seat_limit")
    private Integer seatLimit;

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
