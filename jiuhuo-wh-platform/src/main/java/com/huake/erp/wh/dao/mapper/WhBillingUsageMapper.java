package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhBillingUsage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 外呼平台-用量流水 Mapper
 *
 * @author mcf
 * @since 2026-11-20
 */
@Mapper
public interface WhBillingUsageMapper extends BaseMapper<WhBillingUsage> {

    /**
     * 按线路汇总某日期之后的线路成本与切片数（线路列表页「今日成本」用）。
     *
     * @param lineIds 线路 id
     * @param startDate 起始日期
     * @return lineId/lineCost/slices/billableSec/calls
     */
    @Select("<script>"
            + "SELECT line_id AS lineId, SUM(line_cost) AS lineCost, "
            + "SUM(billable_slices) AS slices, SUM(billable_sec) AS billableSec, COUNT(*) AS calls "
            + "FROM wh_billing_usage WHERE delete_flag = 0 AND line_id IS NOT NULL "
            + "AND usage_date &gt;= #{startDate} AND line_id IN "
            + "<foreach collection='lineIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY line_id"
            + "</script>")
    List<Map<String, Object>> statByLine(@Param("lineIds") List<Long> lineIds, @Param("startDate") Date startDate);

    /**
     * 某租户账期客户费合计（账单勾稽用）。
     */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM wh_billing_usage "
            + "WHERE tenant_id = #{tenantId} AND period = #{period} AND delete_flag = 0")
    java.math.BigDecimal sumAmountByPeriod(@Param("tenantId") Long tenantId, @Param("period") String period);

    /**
     * 某租户账期线路成本合计（毛利与对账用）。
     */
    @Select("SELECT COALESCE(SUM(line_cost), 0) FROM wh_billing_usage "
            + "WHERE tenant_id = #{tenantId} AND period = #{period} AND delete_flag = 0")
    java.math.BigDecimal sumLineCostByPeriod(@Param("tenantId") Long tenantId, @Param("period") String period);

    /**
     * 某租户账期迟到补单条数：费用发生在账期内，但落库时间晚于账期结束。
     */
    @Select("SELECT COUNT(*) FROM wh_billing_usage "
            + "WHERE tenant_id = #{tenantId} AND period = #{period} AND delete_flag = 0 "
            + "AND create_time > #{periodEnd}")
    int countLateUsage(@Param("tenantId") Long tenantId, @Param("period") String period,
                       @Param("periodEnd") Date periodEnd);
}
