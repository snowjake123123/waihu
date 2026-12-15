package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.entity.WhCallTask;
import com.huake.erp.wh.entity.WhCallTaskCustomer;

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
}
