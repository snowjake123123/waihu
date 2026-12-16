package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhPhoneAuth;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 外呼电话授权 Mapper
 *
 * @author mcf
 * @since 2026-11-13
 */
@Mapper
public interface WhPhoneAuthMapper extends BaseMapper<WhPhoneAuth> {

    /**
     * 原子累加坐席本月话费与通话次数，避免并发回调「读-改-写」互相覆盖。
     *
     * @param tenantId 租户
     * @param userId 坐席用户 id
     * @param feeDelta 话费增量，可为负（补差）
     * @param countDelta 次数增量
     * @return 影响行数
     */
    @Update("UPDATE wh_phone_auth SET month_fee = GREATEST(COALESCE(month_fee, 0) + #{feeDelta}, 0), "
            + "month_call_count = COALESCE(month_call_count, 0) + #{countDelta}, update_time = NOW() "
            + "WHERE user_id = #{userId} AND tenant_id = #{tenantId} AND delete_flag = 0")
    int addMonthUsage(@Param("tenantId") Long tenantId,
                      @Param("userId") Long userId,
                      @Param("feeDelta") BigDecimal feeDelta,
                      @Param("countDelta") int countDelta);
}
