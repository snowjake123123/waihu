package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhAccountFlow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.Date;

@Mapper
public interface WhAccountFlowMapper extends BaseMapper<WhAccountFlow> {

    /**
     * 账期内入账合计（充值 + 赠送）。
     */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM wh_account_flow "
            + "WHERE tenant_id = #{tenantId} AND period = #{period} "
            + "AND flow_type IN ('RECHARGE','GIFT') AND direction = 1")
    BigDecimal sumRecharge(@Param("tenantId") Long tenantId, @Param("period") String period);

    /**
     * 账期内调整净额（可为负）。
     */
    @Select("SELECT COALESCE(SUM(direction * amount), 0) FROM wh_account_flow "
            + "WHERE tenant_id = #{tenantId} AND period = #{period} AND flow_type = 'ADJUST'")
    BigDecimal sumAdjust(@Param("tenantId") Long tenantId, @Param("period") String period);

    /**
     * 账期开始前最后一个余额（期初余额兜底）。
     */
    @Select("SELECT balance_after FROM wh_account_flow "
            + "WHERE tenant_id = #{tenantId} AND create_time < #{before} ORDER BY create_time DESC, id DESC LIMIT 1")
    BigDecimal balanceBefore(@Param("tenantId") Long tenantId, @Param("before") Date before);

    /**
     * 全部流水净额，用于「流水重算余额 = 账户余额」校验。
     */
    @Select("SELECT COALESCE(SUM(direction * amount), 0) FROM wh_account_flow WHERE tenant_id = #{tenantId}")
    BigDecimal sumNet(@Param("tenantId") Long tenantId);
}
