package com.huake.erp.wh.service;

import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhPostcallTask;
import com.huake.erp.wh.vo.req.WhPostcallPageReqVo;

import java.util.List;
import java.util.Map;

/**
 * 通话后处理流水线服务（CDR → ASR → SUMMARY → ERP_WRITEBACK）。
 *
 * <p>任务表驱动：入队只落 {@code wh_postcall_task}，执行器按任务表消费，
 * 进程重启、失败补偿、人工重试全部围绕任务表，不依赖线程内存。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
public interface WhPostcallService {

    /**
     * 通话落库后入队（须在事务提交后调用）。
     *
     * @param record       通话记录
     * @param triggerSource CALLBACK/MANUAL/SCHEDULE
     * @param operatorId   手动触发人，自动为空
     * @return 新创建的任务数
     */
    int enqueueForRecord(WhCallRecord record, String triggerSource, Long operatorId);

    /**
     * 单通话后处理状态（三阶段 + 时间线）。
     */
    Map<String, Object> status(Long recordId);

    /**
     * 批量后处理状态，避免列表页 N+1。
     */
    Map<Long, Map<String, Object>> batchStatus(List<Long> recordIds);

    /**
     * 运维队列分页（平台端，可跨租户）。
     */
    Map<String, Object> page(WhPostcallPageReqVo reqVo);

    /**
     * 成功率/平均耗时/失败 TOP 错误码。
     */
    Map<String, Object> statistics();

    /**
     * 手动重试指定阶段。
     */
    Map<String, Object> retry(Long recordId, String stage, Long operatorId);

    /**
     * 按任务id重试（运维队列批量重试用）。
     */
    Map<String, Object> retryByTaskId(Long taskId, Long operatorId);

    /**
     * 手动跳过指定阶段（写审计）。
     */
    Map<String, Object> skip(Long recordId, String stage, String reason, Long operatorId);

    /**
     * 取当前租户可执行任务（调用方需已绑定租户）。
     */
    List<WhPostcallTask> pendingTasks(int limit);

    /**
     * 同步执行一批可执行任务，返回执行条数。
     */
    int dispatchPending(int limit);

    /**
     * 同步执行单个任务（内部抢占 RUNNING，抢不到返回 false）。
     */
    boolean executeTask(WhPostcallTask task);

    /**
     * 补偿：RUNNING 超时回收 + FAILED 到点重跑。
     */
    int compensate();

    /**
     * 读取开关与参数。
     */
    Map<String, Object> config();

    /**
     * 写入开关与参数。
     */
    void saveConfig(Map<String, Object> body);
}
