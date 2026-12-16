package com.huake.erp.wh.vo.req;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 通话记录分页查询请求
 *
 * @author mcf
 * @since 2026-11-13
 */
@Data
@ApiModel(value = "WhCallRecordPageReqVo", description = "通话记录分页查询请求")
public class WhCallRecordPageReqVo {

    @ApiModelProperty(value = "主叫人姓名")
    private String callerUserName;

    @ApiModelProperty(value = "主叫人id")
    private Long callerUserId;

    @ApiModelProperty(value = "坐席（主叫人）id 列表，前端多选")
    private List<Long> callerUserIds;

    @ApiModelProperty(value = "通话状态：DIALING/CONNECTED/NO_ANSWER/BUSY/INVALID")
    private String status;

    @ApiModelProperty(value = "认领状态：NONE/CLAIMED/IGNORED")
    private String claimStatus;

    @ApiModelProperty(value = "被叫号码/联系人关键字")
    private String keyword;

    @ApiModelProperty(value = "档案归属：CUSTOMER/SUPPLIER/LOGISTICS/OTHER（历史 CARRIER/DEALINGS 读取兼容）")
    private String targetType;

    @ApiModelProperty(value = "通话开始时间")
    private Date startTime;

    @ApiModelProperty(value = "通话结束时间")
    private Date endTime;

    @ApiModelProperty(value = "页码")
    private Integer pageNum = 1;

    @ApiModelProperty(value = "每页条数")
    private Integer pageSize = 10;
}
