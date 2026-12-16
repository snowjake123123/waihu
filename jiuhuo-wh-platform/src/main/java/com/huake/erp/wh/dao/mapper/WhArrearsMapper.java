package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhArrears;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 欠费流水 Mapper
 *
 * @author mcf
 * @since 2026-12-09
 */
@Mapper
public interface WhArrearsMapper extends BaseMapper<WhArrears> {

    /**
     * 按通话补差：一条通话一条欠费明细（唯一键 {@code uk_arrears_call}），
     * CDR 二次结算产生的新增欠费必须累加到已有明细分上，而不是新插一行被唯一键挡掉。
     *
     * <p>注意：状态判断写在 {@code amount} 赋值之前。MySQL 的 UPDATE 赋值从左到右生效，
     * 先更新 amount 再判断会让「已补缴金额 ≥ 新欠费金额」的判断读到新值。</p>
     *
     * @param callRecordId 通话记录 id
     * @param delta        本次新增欠费金额
     * @param remark       补差备注
     * @return 影响行数；0 表示该通话还没有欠费明细
     */
    @Update("UPDATE wh_arrears SET "
            + "status = CASE WHEN paid_amount >= amount + #{delta} THEN 'PAID' ELSE 'UNPAID' END, "
            + "amount = amount + #{delta}, "
            + "remark = #{remark}, "
            + "update_time = NOW() "
            + "WHERE call_record_id = #{callRecordId} AND delete_flag = 0")
    int topUpByCallRecord(@Param("callRecordId") Long callRecordId,
                          @Param("delta") BigDecimal delta,
                          @Param("remark") String remark);
}
