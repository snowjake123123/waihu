package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.huake.erp.model.base.model.BaseModel;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 坐席技能组
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_seat_skill")
@ApiModel("坐席技能组")
public class WhSeatSkill extends BaseModel {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("技能组编码，如 VIP/COMPLAINT")
    private String groupCode;

    @ApiModelProperty("技能组名称")
    private String groupName;

    @ApiModelProperty("线路商侧技能组ID")
    private String providerSkillId;

    @ApiModelProperty("分配策略：LONGEST_IDLE/ROUND_ROBIN/LEAST_CALLS")
    private String strategy;

    @ApiModelProperty("数值小者优先")
    private Integer priority;

    @ApiModelProperty("1启用 0停用")
    private Integer status;

    private String remark;

    @ApiModelProperty("组织id，0=租户级")
    private Long orgId;
}
