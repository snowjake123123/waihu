package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

/**
 * 受限电话（黑名单）台账
 * <p>
 * 号码明文入库以便拨号时直接比对，页面上由前端脱敏为 138****8000 展示。
 * 解除不做物理删除，只把 status 置为 RELEASED 并记录解除人、解除时间与说明，保留审计痕迹。
 *
 * @author mcf
 * @since 2026-12-10
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_restricted_phone")
@ApiModel("受限电话")
public class WhRestrictedPhone extends BaseModel {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("受限号码")
    private String phone;

    @ApiModelProperty("号码后 8 位，导入命中匹配用")
    @TableField("phone_suffix")
    private String phoneSuffix;

    @ApiModelProperty("关联公司/档案名称")
    private String companyName;

    @ApiModelProperty("联系人")
    private String contactName;

    @ApiModelProperty("限制原因")
    private String restrictReason;

    @ApiModelProperty("来源：MANUAL / IMPORT / COMPLAINT / CUSTOMER")
    private String source;

    @ApiModelProperty("操作人 ID")
    private Long operatorId;

    @ApiModelProperty("操作人姓名")
    private String operatorName;

    @ApiModelProperty("生效时间")
    private Date effectiveTime;

    @ApiModelProperty("状态：ACTIVE 生效中 / RELEASED 已解除")
    private String status;

    @ApiModelProperty("解除时间")
    private Date releaseTime;

    @ApiModelProperty("解除人 ID")
    private Long releaseBy;

    @ApiModelProperty("解除人姓名")
    private String releaseByName;

    @ApiModelProperty("解除说明")
    private String releaseRemark;
}
