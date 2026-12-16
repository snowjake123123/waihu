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
 * 外呼坐席档案：可派单的服务单元，与电话授权（能否用外显号拨号）解耦
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wh_seat")
@ApiModel("外呼坐席")
public class WhSeat extends BaseModel {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("坐席号，租户内唯一")
    private String seatNo;

    @ApiModelProperty("坐席名称/工号姓名")
    private String seatName;

    @ApiModelProperty("关联员工id")
    private Long userId;

    @ApiModelProperty("员工姓名快照")
    private String userName;

    private Long deptId;

    private String deptName;

    @ApiModelProperty("组织id，0=租户级")
    private Long orgId;

    private String orgName;

    @ApiModelProperty("所属应用 wh_platform_app.id")
    private Long appId;

    @ApiModelProperty("对应电话授权 wh_phone_auth.id")
    private Long phoneAuthId;

    @ApiModelProperty("分机号/软电话分机")
    private String extension;

    @ApiModelProperty("线路商侧座席账号")
    private String staffId;

    @ApiModelProperty("单坐席最大并发通话数，默认1")
    private Integer maxConcurrent;

    @ApiModelProperty("日呼叫上限，0=不限")
    private Integer dailyCallLimit;

    @ApiModelProperty("主技能组快照")
    private Long skillGroupId;

    @ApiModelProperty("NORMAL普通/SUPERVISOR班长")
    private String seatType;

    @ApiModelProperty("ENABLED启用/DISABLED停用")
    private String status;

    @ApiModelProperty("冗余最新在线态，权威值在 wh_seat_state")
    private String workStatus;

    private String remark;
}
