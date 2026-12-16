package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhSeatStateLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;
import java.util.Map;

@Mapper
public interface WhSeatStateLogMapper extends BaseMapper<WhSeatStateLog> {

    /**
     * 工时报表：按坐席 + 自然日汇总各状态持续秒数。
     * duration_sec 记录的是「离开 from_state 时」的停留时长，因此 OFFICE 态不参与在线时长。
     */
    @Select("SELECT seat_id AS seatId, DATE(change_time) AS workDate, "
            + "SUM(CASE WHEN from_state = 'IDLE' THEN duration_sec ELSE 0 END) AS idleSec, "
            + "SUM(CASE WHEN from_state = 'RINGING' THEN duration_sec ELSE 0 END) AS ringingSec, "
            + "SUM(CASE WHEN from_state = 'TALKING' THEN duration_sec ELSE 0 END) AS talkSec, "
            + "SUM(CASE WHEN from_state = 'ACW' THEN duration_sec ELSE 0 END) AS acwSec, "
            + "SUM(CASE WHEN from_state = 'BREAK' THEN duration_sec ELSE 0 END) AS breakSec, "
            + "SUM(CASE WHEN from_state IN ('IDLE','RINGING','TALKING','ACW','BREAK') THEN duration_sec ELSE 0 END) AS onlineSec "
            + "FROM wh_seat_state_log WHERE delete_flag = 0 AND change_time >= #{start} AND change_time < #{end} "
            + "GROUP BY seat_id, DATE(change_time) ORDER BY workDate DESC, seat_id ASC")
    List<Map<String, Object>> sumWorktime(@Param("start") Date start, @Param("end") Date end);
}
