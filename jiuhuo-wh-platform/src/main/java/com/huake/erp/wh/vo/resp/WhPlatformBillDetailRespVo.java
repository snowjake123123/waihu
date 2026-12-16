package com.huake.erp.wh.vo.resp;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 平台端账单详情（含成本与毛利，仅运营可见）。
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel(value = "WhPlatformBillDetailRespVo", description = "平台端账单详情")
public class WhPlatformBillDetailRespVo extends WhBillDetailRespVo {

    @ApiModelProperty(value = "本期线路成本合计")
    private BigDecimal totalLineCost;

    @ApiModelProperty(value = "毛利=账单总额-线路成本")
    private BigDecimal grossProfit;

    @ApiModelProperty(value = "迟到补单条数")
    private Integer lateUsageCount;
}
