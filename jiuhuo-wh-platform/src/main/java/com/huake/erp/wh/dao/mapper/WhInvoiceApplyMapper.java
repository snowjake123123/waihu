package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhInvoiceApply;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

@Mapper
public interface WhInvoiceApplyMapper extends BaseMapper<WhInvoiceApply> {

    /**
     * 某账期已开票合计。
     */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM wh_invoice_apply "
            + "WHERE tenant_id = #{tenantId} AND period = #{period} AND status = 'ISSUED' AND delete_flag = 0")
    BigDecimal sumIssued(@Param("tenantId") Long tenantId, @Param("period") String period);

    /**
     * 租户全部已开票合计。
     */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM wh_invoice_apply "
            + "WHERE tenant_id = #{tenantId} AND status = 'ISSUED' AND delete_flag = 0")
    BigDecimal sumIssuedAll(@Param("tenantId") Long tenantId);

    /**
     * 租户在途（已申请/已审核）开票合计。
     */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM wh_invoice_apply "
            + "WHERE tenant_id = #{tenantId} AND status IN ('APPLIED','APPROVED') AND delete_flag = 0")
    BigDecimal sumInFlight(@Param("tenantId") Long tenantId);
}
