package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhRecharge;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface WhRechargeMapper extends BaseMapper<WhRecharge> {

    /**
     * 事务内加锁读取充值单，串行化同一笔充值的并发确认。
     */
    @Select("SELECT * FROM wh_recharge WHERE id = #{id} AND delete_flag = 0 FOR UPDATE")
    WhRecharge selectByIdForUpdate(@Param("id") Long id);

    /**
     * 按外部支付单号查（幂等键）。
     */
    @Select("SELECT * FROM wh_recharge WHERE order_no = #{orderNo} AND delete_flag = 0 LIMIT 1")
    WhRecharge selectByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 某租户累计已到账充值（含赠送），用于账户概览。
     */
    @Select("SELECT COALESCE(SUM(amount + gift_amount), 0) FROM wh_recharge "
            + "WHERE tenant_id = #{tenantId} AND pay_status = 'PAID' AND delete_flag = 0")
    java.math.BigDecimal sumPaidAmount(@Param("tenantId") Long tenantId);

    /**
     * 某租户累计已到账充值本金（不含赠送），作为可开票金额上限。
     */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM wh_recharge "
            + "WHERE tenant_id = #{tenantId} AND pay_status = 'PAID' AND delete_flag = 0")
    java.math.BigDecimal sumPaidPrincipal(@Param("tenantId") Long tenantId);
}
