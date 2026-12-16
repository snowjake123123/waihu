package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.entity.WhCallTask;
import com.huake.erp.wh.entity.WhCallTaskCustomer;
import com.huake.erp.wh.entity.WhTaskProgressSnapshot;

import java.util.List;
import java.util.Map;

/**
 * 外呼任务 Service
 * @author mcf
 */
public interface WhCallTaskService {

    BaseResult<Page<WhCallTask>> page(Map<String, Object> params);

    BaseResult<WhCallTask> create(WhCallTask task, List<WhCallTaskCustomer> customers);

    BaseResult<WhCallTask> update(WhCallTask task, List<WhCallTaskCustomer> customers);

    BaseResult<WhCallTask> detail(Long id);

    BaseResult<List<WhCallTaskCustomer>> taskCustomers(Long taskId);

    BaseResult<Integer> close(Long id);

    BaseResult<Integer> reopen(Long id);

    BaseResult<Integer> delete(Long id);

    /**
     * 暂停任务：PENDING/DIALING → PAUSED
     */
    BaseResult<Map<String, Object>> pause(Long id, String reason);

    /**
     * 继续任务：PAUSED → PENDING，并立即允许派单
     */
    BaseResult<Map<String, Object>> resume(Long id);

    /**
     * 单任务实时进度
     */
    BaseResult<Map<String, Object>> progress(Long id);

    /**
     * 列表页批量进度
     */
    BaseResult<Map<String, Object>> progressBatch(List<Long> taskIds);

    /**
     * 进度趋势（读快照表）
     */
    BaseResult<List<WhTaskProgressSnapshot>> progressTrend(Long id, Integer limit);
}
