package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhTenantAccount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 租户资金账户 Mapper
 *
 * @author mcf
 * @since 2026-12-09
 */
@Mapper
public interface WhTenantAccountMapper extends BaseMapper<WhTenantAccount> {

    /**
     * 行锁读取租户资金账户，用于结算时串行化同一租户的余额/欠费更新。
     *
     * @param tenantId 租户
     * @return 账户
     */
    @Select("SELECT * FROM wh_tenant_account WHERE tenant_id = #{tenantId} AND delete_flag = 0 LIMIT 1 FOR UPDATE")
    WhTenantAccount selectByTenantForUpdate(@Param("tenantId") Long tenantId);

    /**
     * 原子扣减余额、累加欠费，并更新账户状态。
     *
     * <p>只做增量运算，不整行覆盖；即使行锁失效也不会丢失其它并发结算的结果。</p>
     *
     * <p>注意：状态由调用方基于加锁读取到的旧欠费计算后传入。MySQL 的 UPDATE
     * 赋值按从左到右生效，若在 SQL 里先自增 arrears_amount 再判断，会读到新值，
     * 导致信用额度被提前触发（旧欠费 + 2×本次 &gt; 额度）。</p>
     *
     * @param id 账户 id
     * @param paidAmount 从余额扣减的金额
     * @param arrearsDelta 新增欠费金额
     * @param status 结算后的账户状态（1 正常，2 超额限制）
     * @return 影响行数
     */
    @Update("UPDATE wh_tenant_account SET status = #{status}, "
            + "balance = balance - #{paidAmount}, "
            + "arrears_amount = arrears_amount + #{arrearsDelta}, "
            + "arrears_since = CASE WHEN #{arrearsDelta} > 0 AND arrears_since IS NULL THEN NOW() ELSE arrears_since END, "
            + "update_time = NOW() WHERE id = #{id}")
    int applySettlement(@Param("id") Long id,
                        @Param("paidAmount") BigDecimal paidAmount,
                        @Param("arrearsDelta") BigDecimal arrearsDelta,
                        @Param("status") Integer status);
}
