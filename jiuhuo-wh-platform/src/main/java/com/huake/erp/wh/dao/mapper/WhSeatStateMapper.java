package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhSeatState;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface WhSeatStateMapper extends BaseMapper<WhSeatState> {

    /**
     * 各状态人数（状态看板/实时汇总）
     */
    @Select("SELECT state, COUNT(*) AS total FROM wh_seat_state WHERE delete_flag = 0 GROUP BY state")
    List<Map<String, Object>> countByState();
}
