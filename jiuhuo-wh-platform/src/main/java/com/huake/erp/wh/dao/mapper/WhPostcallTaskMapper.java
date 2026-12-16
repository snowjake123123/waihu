package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhPostcallTask;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

@Mapper
public interface WhPostcallTaskMapper extends BaseMapper<WhPostcallTask> {

    /**
     * 幂等入队：唯一键 {@code uk_postcall_idem(tenant_id, idem_key, delete_flag)} 兜底。
     * 已存在时不新增，仅刷新更新时间。
     *
     * @return 1=新增成功，0=任务已存在
     */
    @Insert("INSERT IGNORE INTO wh_postcall_task "
            + "(id, call_record_id, task_no, stage, status, retry_count, max_retry, next_retry_time, "
            + " error_code, error_msg, trigger_source, idem_key, operator_id, create_time, update_time, delete_flag, tenant_id) "
            + "VALUES (#{id}, #{callRecordId}, #{taskNo}, #{stage}, #{status}, #{retryCount}, #{maxRetry}, #{nextRetryTime}, "
            + " #{errorCode}, #{errorMsg}, #{triggerSource}, #{idemKey}, #{operatorId}, NOW(), NOW(), 0, #{tenantId})")
    int insertIgnore(WhPostcallTask task);

    /**
     * 抢占执行权：只有 PENDING 的任务能被置为 RUNNING。
     * 多实例部署时靠 affected rows = 1 保证同一任务只被执行一次。
     */
    @Update("UPDATE wh_postcall_task SET status = 'RUNNING', start_time = NOW(), error_code = NULL, "
            + "error_msg = NULL, update_time = NOW() WHERE id = #{id} AND status = 'PENDING' AND delete_flag = 0")
    int claim(@Param("id") Long id);

    /**
     * 扫描可执行任务：PENDING 且（无下次重试时间 或 已到点）。
     */
    @Select("SELECT * FROM wh_postcall_task WHERE status = 'PENDING' AND delete_flag = 0 "
            + "AND (next_retry_time IS NULL OR next_retry_time <= NOW()) "
            + "ORDER BY id LIMIT #{limit}")
    List<WhPostcallTask> selectDispatchable(@Param("limit") int limit);

    /**
     * 跨租户扫描可执行任务（定时任务用，调用方需显式绑定/忽略租户）。
     */
    @Select("SELECT DISTINCT tenant_id FROM wh_postcall_task "
            + "WHERE status IN ('PENDING','RUNNING','FAILED') AND delete_flag = 0")
    List<Long> selectActiveTenantIds();

    /**
     * 卡死回收：RUNNING 且开始时间早于阈值，重置为 PENDING 并累加重试次数。
     */
    @Update("UPDATE wh_postcall_task SET status = 'PENDING', retry_count = retry_count + 1, "
            + "next_retry_time = NULL, error_code = 'TIMEOUT', error_msg = '执行超时，已回收重试', update_time = NOW() "
            + "WHERE id = #{id} AND status = 'RUNNING' AND start_time < #{threshold}")
    int reclaimTimeout(@Param("id") Long id, @Param("threshold") java.util.Date threshold);

    /**
     * 按阶段统计（运维看板）：总数/成功/失败/平均耗时。
     */
    @Select("SELECT stage, COUNT(*) AS total, "
            + "SUM(CASE WHEN status = 'SUCCESS' THEN 1 ELSE 0 END) AS success, "
            + "SUM(CASE WHEN status IN ('FAILED','DEAD') THEN 1 ELSE 0 END) AS failed, "
            + "AVG(CASE WHEN status = 'SUCCESS' THEN duration_ms END) AS avgMs "
            + "FROM wh_postcall_task WHERE delete_flag = 0 GROUP BY stage")
    List<Map<String, Object>> statisticsByStage();

    /**
     * 失败 TOP 错误码。
     */
    @Select("SELECT error_code AS code, COUNT(*) AS count FROM wh_postcall_task "
            + "WHERE delete_flag = 0 AND status IN ('FAILED','DEAD') AND error_code IS NOT NULL "
            + "GROUP BY error_code ORDER BY count DESC LIMIT 10")
    List<Map<String, Object>> topErrors();
}
