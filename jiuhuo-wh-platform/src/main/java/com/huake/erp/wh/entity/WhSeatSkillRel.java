package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.Date;

/**
 * 坐席与技能组关系
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName("wh_seat_skill_rel")
@ApiModel("坐席技能组关系")
public class WhSeatSkillRel {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long seatId;

    private Long skillGroupId;

    @ApiModelProperty("技能等级，1-5，高者优先")
    private Integer level;

    @ApiModelProperty("是否主技能组：1是 0否")
    private Integer isPrimary;

    private Date createTime;

    @TableLogic
    private Integer deleteFlag;

    private Long tenantId;
}
