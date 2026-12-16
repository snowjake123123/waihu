package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.entity.WhSeat;
import com.huake.erp.wh.entity.WhSeatSkill;

import java.util.List;
import java.util.Map;

/**
 * 坐席授权：档案、技能组、实时状态与工时
 *
 * @author mcf
 * @since 2026-12-16
 */
public interface WhSeatService {

    BaseResult<Page<Map<String, Object>>> page(Map<String, Object> params);

    BaseResult<Map<String, Object>> detail(Long id);

    BaseResult<WhSeat> save(WhSeat seat, List<Map<String, Object>> skillGroups);

    BaseResult<WhSeat> update(WhSeat seat, List<Map<String, Object>> skillGroups);

    BaseResult<Integer> changeStatus(Long id, String status);

    BaseResult<Integer> delete(Long id);

    BaseResult<WhSeat> changeNo(Long id, String seatNo);

    BaseResult<Page<WhSeatSkill>> skillPage(Map<String, Object> params);

    BaseResult<WhSeatSkill> saveSkill(WhSeatSkill skill);

    BaseResult<Integer> deleteSkill(Long id);

    BaseResult<Integer> bindSkills(List<Long> seatIds, List<Map<String, Object>> skillGroups);

    BaseResult<Map<String, Object>> changeState(String state, String breakReason, Long seatId,
                                                String source, Long operatorId);

    BaseResult<Map<String, Object>> heartbeat(Map<String, Object> body);

    BaseResult<Map<String, Object>> selfState();

    BaseResult<Page<Map<String, Object>>> statePage(Map<String, Object> params);

    BaseResult<Integer> forceState(Map<String, Object> body);

    BaseResult<Map<String, Object>> statistics();

    BaseResult<List<Map<String, Object>>> worktime(Map<String, Object> params);

    /**
     * 当前登录人的坐席（无坐席返回 null）
     */
    WhSeat findByUserId(Long userId);

    /**
     * 指定坐席的实时状态（不存在返回 null）
     */
    com.huake.erp.wh.entity.WhSeatState getState(Long seatId);

    /**
     * 系统驱动状态流转（呼叫/挂断/超时），不做登录态校验
     */
    void systemState(Long seatId, String state, Long callId, Long taskId, String reason);

    /**
     * 心跳超时下线 + ACW 超时回空闲
     *
     * @return 处理人数
     */
    int heartbeatTimeoutScan();
}
