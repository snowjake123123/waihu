package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 外呼通话记录 Mapper
 *
 * @author mcf
 * @since 2026-11-13
 */
@Mapper
public interface WhCallRecordMapper extends BaseMapper<WhCallRecord> {

    /**
     * 按线路汇总某时间之后的通话量与接通量（线路列表页「今日通话/接通率」用）。
     *
     * @param lineIds 线路 id
     * @param start 起始时间
     * @return lineId/total/connected
     */
    @Select("<script>"
            + "SELECT line_id AS lineId, COUNT(*) AS total, "
            + "SUM(CASE WHEN status IN ('CONNECTED','COMPLETED') THEN 1 ELSE 0 END) AS connected "
            + "FROM wh_call_record WHERE delete_flag = 0 AND line_id IS NOT NULL "
            + "AND call_time &gt;= #{start} AND line_id IN "
            + "<foreach collection='lineIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY line_id"
            + "</script>")
    List<Map<String, Object>> statByLine(@Param("lineIds") List<Long> lineIds, @Param("start") Date start);
}
