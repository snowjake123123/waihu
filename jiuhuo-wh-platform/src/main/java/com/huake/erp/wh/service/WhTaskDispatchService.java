package com.huake.erp.wh.service;

import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.entity.WhCallTask;

import java.util.Map;

/**
 * 任务执行闭环：自动分配、原子领取、重试、超时扫描、进度快照
 *
 * @author mcf
 * @since 2026-12-16
 */
public interface WhTaskDispatchService {

    /**
     * 批量分配名单（手工/自动）
     */
    BaseResult<Map<String, Object>> assign(Map<String, Object> body);

    /**
     * 预览分配结果（不落库）
     */
    BaseResult<Map<String, Object>> preview(Map<String, Object> body);

    /**
     * 坐席原子领取下一条名单
     */
    BaseResult<Map<String, Object>> pick(Map<String, Object> body);

    /**
     * 回收未拨打名单重新分配
     */
    BaseResult<Integer> resetAssign(Long taskId);

    /**
     * 手动重试
     */
    BaseResult<Map<String, Object>> retry(Long taskId, Map<String, Object> body);

    /**
     * 修改重试策略
     */
    BaseResult<WhCallTask> updateRetryPolicy(Long taskId, Map<String, Object> body);

    /**
     * 扫描到点重试 + DIALING 超时收口
     *
     * @return 处理条数
     */
    int scanRetry();

    /**
     * 写入进度快照（整十分钟）
     *
     * @return 处理任务数
     */
    int snapshotProgress();
}
