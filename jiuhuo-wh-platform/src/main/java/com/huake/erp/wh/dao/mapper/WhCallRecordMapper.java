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

    /**
     * 单任务当日通话统计：调用量、接通量、平均通话时长（仅接通话单）。
     */
    @Select("SELECT COUNT(*) AS todayCalled, "
            + "SUM(CASE WHEN status IN ('CONNECTED','COMPLETED') THEN 1 ELSE 0 END) AS todayConnected, "
            + "AVG(CASE WHEN status IN ('CONNECTED','COMPLETED') THEN duration_sec ELSE NULL END) AS avgDurationSec "
            + "FROM wh_call_record WHERE task_id = #{taskId} AND delete_flag = 0 AND call_time >= #{start}")
    Map<String, Object> statTaskToday(@Param("taskId") Long taskId, @Param("start") Date start);

    /**
     * 任务在指定时间之后的呼叫量，用于估算完成时间。
     */
    @Select("SELECT COUNT(*) FROM wh_call_record WHERE task_id = #{taskId} AND delete_flag = 0 "
            + "AND call_time >= #{start}")
    int countTaskCallsSince(@Param("taskId") Long taskId, @Param("start") Date start);

    /**
     * 全租户当日通话统计：调用量、接通量、平均通话时长（坐席实时汇总用）。
     */
    @Select("SELECT COUNT(*) AS calls, "
            + "SUM(CASE WHEN status IN ('CONNECTED','COMPLETED') THEN 1 ELSE 0 END) AS connected, "
            + "AVG(CASE WHEN status IN ('CONNECTED','COMPLETED') THEN duration_sec ELSE NULL END) AS avgDurationSec "
            + "FROM wh_call_record WHERE delete_flag = 0 AND call_time >= #{start}")
    Map<String, Object> statToday(@Param("start") Date start);

    /**
     * 按主叫员工聚合当日通话/接通/时长/话费（坐席列表用）。
     */
    @Select("<script>"
            + "SELECT caller_user_id AS userId, COUNT(*) AS calls, "
            + "SUM(CASE WHEN status IN ('CONNECTED','COMPLETED') THEN 1 ELSE 0 END) AS connected, "
            + "SUM(CASE WHEN status IN ('CONNECTED','COMPLETED') THEN duration_sec ELSE 0 END) AS talkSec, "
            + "SUM(fee) AS fee "
            + "FROM wh_call_record WHERE delete_flag = 0 AND call_time &gt;= #{start} AND caller_user_id IN "
            + "<foreach collection='userIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY caller_user_id"
            + "</script>")
    List<Map<String, Object>> statByCallerUsers(@Param("userIds") List<Long> userIds, @Param("start") Date start);
}
