package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhCallTaskCustomer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

@Mapper
public interface WhCallTaskCustomerMapper extends BaseMapper<WhCallTaskCustomer> {

    /**
     * 选取一条可领取名单：优先已分配给本人、其次公共池；未到重试时间的跳过；
     * 锁超时（坐席掉线）的名单允许被重新领取。
     */
    @Select("SELECT id FROM wh_call_task_customer "
            + "WHERE task_id = #{taskId} AND delete_flag = 0 "
            + "AND (assign_user_id = #{userId} OR assign_user_id IS NULL) "
            + "AND dial_status = 'PENDING' "
            + "AND (next_retry_time IS NULL OR next_retry_time <= NOW()) "
            + "AND (lock_by IS NULL OR lock_time < DATE_SUB(NOW(), INTERVAL #{lockSeconds} SECOND)) "
            + "ORDER BY (next_retry_time IS NULL) DESC, next_retry_time ASC, id ASC LIMIT 1")
    Long selectPickCandidate(@Param("taskId") Long taskId,
                             @Param("userId") Long userId,
                             @Param("lockSeconds") int lockSeconds);

    /**
     * 条件更新抢占名单：只有仍处于 PENDING 且锁已释放时才能领取成功，
     * 返回 1 表示抢占成功，0 表示已被其他坐席领走。
     */
    @Update("UPDATE wh_call_task_customer "
            + "SET lock_by = #{userId}, lock_time = NOW(), assign_user_id = #{userId}, "
            + "assign_user_name = #{userName}, assign_time = NOW(), "
            + "dial_status = 'DIALING', last_attempt_time = NOW(), attempt_count = attempt_count + 1 "
            + "WHERE id = #{id} AND delete_flag = 0 AND dial_status = 'PENDING' "
            + "AND (lock_by IS NULL OR lock_time < DATE_SUB(NOW(), INTERVAL #{lockSeconds} SECOND))")
    int claim(@Param("id") Long id,
              @Param("userId") Long userId,
              @Param("userName") String userName,
              @Param("lockSeconds") int lockSeconds);

    /**
     * 单任务进度聚合（一次 GROUP BY，避免循环查库）
     */
    @Select("SELECT dial_status AS dialStatus, COUNT(*) AS total, "
            + "SUM(CASE WHEN dial_status = 'PENDING' AND (next_retry_time IS NULL OR next_retry_time <= NOW()) THEN 1 ELSE 0 END) AS pendingCnt, "
            + "SUM(CASE WHEN dial_status = 'PENDING' AND next_retry_time > NOW() THEN 1 ELSE 0 END) AS retryCnt, "
            + "SUM(CASE WHEN dial_status = 'DIALING' THEN 1 ELSE 0 END) AS dialingCnt, "
            + "SUM(CASE WHEN dial_status = 'CONNECTED' THEN 1 ELSE 0 END) AS connectedCnt, "
            + "SUM(CASE WHEN dial_status = 'UNREACHED' THEN 1 ELSE 0 END) AS unreachedCnt, "
            + "SUM(CASE WHEN assign_user_id IS NOT NULL THEN 1 ELSE 0 END) AS assignedCnt, "
            + "SUM(attempt_count) AS attemptSum "
            + "FROM wh_call_task_customer WHERE task_id = #{taskId} AND delete_flag = 0 "
            + "GROUP BY dial_status")
    List<Map<String, Object>> countByDialStatus(@Param("taskId") Long taskId);

    /**
     * 按坐席聚合分配与完成情况
     */
    @Select("SELECT assign_user_id AS userId, MAX(assign_user_name) AS userName, COUNT(*) AS assigned, "
            + "SUM(CASE WHEN dial_status IN ('CONNECTED','UNREACHED') THEN 1 ELSE 0 END) AS called, "
            + "SUM(CASE WHEN dial_status = 'CONNECTED' THEN 1 ELSE 0 END) AS connected, "
            + "SUM(CASE WHEN dial_status = 'PENDING' THEN 1 ELSE 0 END) AS pending, "
            + "SUM(CASE WHEN dial_status = 'DIALING' THEN 1 ELSE 0 END) AS dialing "
            + "FROM wh_call_task_customer WHERE task_id = #{taskId} AND delete_flag = 0 "
            + "AND assign_user_id IS NOT NULL GROUP BY assign_user_id")
    List<Map<String, Object>> countByUser(@Param("taskId") Long taskId);

    /**
     * 坐席在途（DIALING）名单数：领取时做并发兜底，避免同一坐席重复领单
     */
    @Select("SELECT COUNT(*) FROM wh_call_task_customer WHERE assign_user_id = #{userId} "
            + "AND dial_status = 'DIALING' AND delete_flag = 0")
    int countDialingByUser(@Param("userId") Long userId);

    /**
     * 批量任务进度（列表页避免 N+1）
     */
    @Select("<script>"
            + "SELECT task_id AS taskId, dial_status AS dialStatus, COUNT(*) AS total, "
            + "SUM(CASE WHEN dial_status = 'PENDING' AND (next_retry_time IS NULL OR next_retry_time &lt;= NOW()) THEN 1 ELSE 0 END) AS pendingCnt, "
            + "SUM(CASE WHEN dial_status = 'PENDING' AND next_retry_time > NOW() THEN 1 ELSE 0 END) AS retryCnt, "
            + "SUM(CASE WHEN dial_status = 'DIALING' THEN 1 ELSE 0 END) AS dialingCnt, "
            + "SUM(CASE WHEN dial_status = 'CONNECTED' THEN 1 ELSE 0 END) AS connectedCnt, "
            + "SUM(CASE WHEN dial_status = 'UNREACHED' THEN 1 ELSE 0 END) AS unreachedCnt "
            + "FROM wh_call_task_customer WHERE delete_flag = 0 AND task_id IN "
            + "<foreach collection='taskIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY task_id, dial_status"
            + "</script>")
    List<Map<String, Object>> countByTaskIds(@Param("taskIds") List<Long> taskIds);

    /**
     * 坐席名下可领取的任务（ANY 模式）
     */
    @Select("SELECT DISTINCT c.task_id FROM wh_call_task_customer c "
            + "JOIN wh_call_task t ON t.id = c.task_id AND t.delete_flag = 0 "
            + "WHERE (c.assign_user_id = #{userId} OR c.assign_user_id IS NULL) "
            + "AND c.delete_flag = 0 AND c.dial_status = 'PENDING' "
            + "AND (c.next_retry_time IS NULL OR c.next_retry_time <= NOW()) "
            + "AND t.status IN ('PENDING','DIALING') LIMIT 20")
    List<Long> listPickTaskIds(@Param("userId") Long userId);

    /**
     * DIALING 超时未回 CDR：由扫描任务判定为未接通
     */
    @Update("UPDATE wh_call_task_customer SET dial_status = 'UNREACHED', fail_code = 'LINE_ERROR', "
            + "fail_reason = '呼叫超时未收到平台回执', next_retry_time = #{nextRetryTime} "
            + "WHERE task_id = #{taskId} AND dial_status = 'DIALING' AND delete_flag = 0 "
            + "AND last_attempt_time < DATE_SUB(NOW(), INTERVAL #{timeoutSeconds} SECOND)")
    int markDialingTimeout(@Param("taskId") Long taskId,
                           @Param("timeoutSeconds") int timeoutSeconds,
                           @Param("nextRetryTime") java.util.Date nextRetryTime);
}
