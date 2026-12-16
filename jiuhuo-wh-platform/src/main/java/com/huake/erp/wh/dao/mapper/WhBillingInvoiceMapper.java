package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhBillingInvoice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

@Mapper
public interface WhBillingInvoiceMapper extends BaseMapper<WhBillingInvoice> {

    /**
     * 租户全部已支付账单金额，作为可开票金额上限。
     */
    @Select("SELECT COALESCE(SUM(total_amount), 0) FROM wh_billing_invoice "
            + "WHERE tenant_id = #{tenantId} AND status = 'PAID' AND delete_flag = 0")
    BigDecimal sumPaidAmount(@Param("tenantId") Long tenantId);

    /**
     * 租户指定账期已支付账单金额。
     */
    @Select("SELECT COALESCE(SUM(total_amount), 0) FROM wh_billing_invoice "
            + "WHERE tenant_id = #{tenantId} AND period = #{period} AND status = 'PAID' AND delete_flag = 0")
    BigDecimal sumPaidAmountByPeriod(@Param("tenantId") Long tenantId, @Param("period") String period);
}
