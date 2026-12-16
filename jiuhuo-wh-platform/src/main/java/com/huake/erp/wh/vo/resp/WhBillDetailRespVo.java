package com.huake.erp.wh.vo.resp;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 企业端账单详情（含费用项，不含成本与毛利）。
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel(value = "WhBillDetailRespVo", description = "企业端账单详情")
public class WhBillDetailRespVo extends WhBillRespVo {

    @ApiModelProperty(value = "费用项")
    private List<Map<String, Object>> items;

    @ApiModelProperty(value = "规则快照说明")
    private String ruleSnapshot;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "本期通话费合计（明细口径）")
    private BigDecimal usageAmount;

    @ApiModelProperty(value = "可开票金额")
    private BigDecimal invoiceableAmount;
}
