package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhTaskDispatchLogMapper;
import com.huake.erp.wh.dao.mapper.WhTaskProgressSnapshotMapper;
import com.huake.erp.wh.entity.WhCallTask;
import com.huake.erp.wh.entity.WhCallTaskCustomer;
import com.huake.erp.wh.entity.WhPhoneAuth;
import com.huake.erp.wh.entity.WhTaskDispatchLog;
import com.huake.erp.wh.entity.WhTaskProgressSnapshot;
import com.huake.erp.wh.service.WhCallTaskService;
import com.huake.erp.wh.service.support.WhDataScopeService;
import com.huake.erp.wh.service.support.WhTaskProgressSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 外呼任务 Service 实现
 * @author mcf
 */
@Service
public class WhCallTaskServiceImpl implements WhCallTaskService {

    @Resource
    private WhCallTaskMapper whCallTaskMapper;
    @Resource
    private WhCallTaskCustomerMapper whCallTaskCustomerMapper;
    @Resource
    private WhPhoneAuthMapper whPhoneAuthMapper;
    @Resource
    private WhTaskDispatchLogMapper whTaskDispatchLogMapper;
    @Resource
    private WhTaskProgressSnapshotMapper whTaskProgressSnapshotMapper;
    @Resource
    private WhTaskProgressSupport whTaskProgressSupport;

    @Resource
    private WhDataScopeService whDataScopeService;

    /**
     * 校验归属坐席是否已开通外呼授权
     * <p>
     * 任务只能派给「坐席与授权」里启用中的坐席，避免没有外呼权限的人拿到任务。
     *
     * @return 校验不通过时返回提示文案，通过返回 null
     */
    private String checkSeatAuthorized(Long userId) {
        if (userId == null) {
            return "请选择归属坐席";
        }
        SecurityUserInfo current = currentUser();
        Long tenantId = current == null ? null : current.getTenantId();
        LambdaQueryWrapper<WhPhoneAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPhoneAuth::getDeleteFlag, 0)
                .eq(WhPhoneAuth::getAuthStatus, 1)
                .eq(WhPhoneAuth::getUserId, userId);
        if (tenantId != null) {
            wrapper.eq(WhPhoneAuth::getTenantId, tenantId);
        }
        if (whPhoneAuthMapper.selectCount(wrapper) > 0) {
            return null;
        }
        return "归属坐席未开通外呼授权，请先在「坐席与授权」中为其授权";
    }

    /**
     * 任务归属不能超出当前账号的数据范围：SELF 只能建自己的任务，DEPT 只能建本组织任务。
     *
     * @return 校验不通过时返回提示文案，通过返回 null
     */
    private String checkOwnerScope(Long ownerUserId, Long ownerOrgId) {
        String scope = whDataScopeService.scope();
        if ("SELF".equals(scope)) {
            Long userId = whDataScopeService.userId();
            if (userId != null && !userId.equals(ownerUserId)) {
                return "当前数据范围为「仅本人」，只能创建自己的外呼任务";
            }
            return null;
        }
        if ("DEPT".equals(scope)) {
            Long orgId = whDataScopeService.orgId();
            if (orgId != null && ownerOrgId != null && !orgId.equals(ownerOrgId)) {
                return "当前数据范围为「本组织」，只能创建本组织的任务";
            }
        }
        return null;
    }

    @Override
    public BaseResult<Page<WhCallTask>> page(Map<String, Object> params) {
        int pageNum = params.get("pageNum") != null ? Integer.parseInt(params.get("pageNum").toString()) : 1;
        int pageSize = params.get("pageSize") != null ? Integer.parseInt(params.get("pageSize").toString()) : 10;
        Page<WhCallTask> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<WhCallTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallTask::getDeleteFlag, 0);
        // 数据权限：SELF 仅本人任务，DEPT 本组织任务，ALL 本租户全量
        whDataScopeService.applyTaskScope(wrapper);
        if (params.get("status") != null && StringUtils.hasText(params.get("status").toString())) {
            wrapper.eq(WhCallTask::getStatus, params.get("status"));
        }
        if (params.get("taskName") != null && StringUtils.hasText(params.get("taskName").toString())) {
            wrapper.like(WhCallTask::getTaskName, params.get("taskName"));
        }
        if (params.get("sourceType") != null && StringUtils.hasText(params.get("sourceType").toString())) {
            wrapper.eq(WhCallTask::getSourceType, params.get("sourceType"));
        }
        if (params.get("ownerUserId") != null && StringUtils.hasText(params.get("ownerUserId").toString())) {
            wrapper.eq(WhCallTask::getOwnerUserId, Long.parseLong(params.get("ownerUserId").toString()));
        }
        // 任务所属日期：按自然日过滤 plan_time
        String taskDate = params.get("taskDate") != null ? params.get("taskDate").toString() : null;
        if (StringUtils.hasText(taskDate)) {
            LocalDate day = LocalDate.parse(taskDate);
            Date start = Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant());
            Date end = Date.from(day.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
            wrapper.ge(WhCallTask::getPlanTime, start).lt(WhCallTask::getPlanTime, end);
        }
        // 排序：时间/数字列，默认创建时间倒序
        String sortField = params.get("sortField") != null ? params.get("sortField").toString() : "";
        boolean asc = params.get("sortOrder") != null && "asc".equalsIgnoreCase(params.get("sortOrder").toString());
        switch (sortField) {
            case "planTime":
                wrapper.orderBy(true, asc, WhCallTask::getPlanTime);
                break;
            case "totalCount":
                wrapper.orderBy(true, asc, WhCallTask::getTotalCount);
                break;
            case "calledCount":
                wrapper.orderBy(true, asc, WhCallTask::getCalledCount);
                break;
            case "connectedCount":
                wrapper.orderBy(true, asc, WhCallTask::getConnectedCount);
                break;
            case "createTime":
                wrapper.orderBy(true, asc, WhCallTask::getCreateTime);
                break;
            default:
                wrapper.orderByDesc(WhCallTask::getCreateTime);
        }
        return BaseResult.ofSuccess(whCallTaskMapper.selectPage(page, wrapper));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<WhCallTask> create(WhCallTask task, List<WhCallTaskCustomer> customers) {
        List<WhCallTaskCustomer> customerList = customers == null ? new ArrayList<>() : customers;
        if (customerList.isEmpty()) {
            return BaseResult.ofFail(4602, "任务名单不能为空，请通过「指定联系人」添加号码");
        }
        // 任务所属日期未选时默认当天
        if (task.getPlanTime() == null) {
            task.setPlanTime(Date.from(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()));
        }
        // 任务归属兜底：未指定负责人时取当前登录用户，避免 owner_user_id 非空约束导致创建失败
        if (task.getOwnerUserId() == null || task.getOwnerOrgId() == null || !StringUtils.hasText(task.getOwnerUserName())) {
            SecurityUserInfo current = currentUser();
            if (current != null) {
                if (task.getOwnerUserId() == null) {
                    task.setOwnerUserId(current.getUserId());
                }
                if (task.getOwnerOrgId() == null) {
                    task.setOwnerOrgId(current.getOrgId());
                }
                if (!StringUtils.hasText(task.getOwnerUserName())) {
                    String name = current.getAdminName();
                    task.setOwnerUserName(StringUtils.hasText(name) ? name : "当前用户");
                }
            }
        }
        task.setTaskNo("WH" + System.currentTimeMillis());
        task.setStatus("PENDING");
        task.setTotalCount(customerList.size());
        task.setCalledCount(0);
        task.setConnectedCount(0);
        // 执行期字段默认值：存量行为不变（手工分配、不自动重试）
        if (!StringUtils.hasText(task.getAssignMode())) {
            task.setAssignMode("MANUAL");
        }
        if (task.getRetryMax() == null) {
            task.setRetryMax(0);
        }
        if (task.getRetryIntervalSec() == null) {
            task.setRetryIntervalSec(1800);
        }
        if (task.getRetryOnlyUnreached() == null) {
            task.setRetryOnlyUnreached(1);
        }
        task.setPendingCount(customerList.size());
        task.setUnreachedCount(0);
        task.setRetryPendingCount(0);
        task.setNextDispatchTime(immediateDispatchTime());
        task.setVersion(0);
        task.setCreateTime(new Date());
        String seatErr = checkSeatAuthorized(task.getOwnerUserId());
        if (seatErr != null) {
            return BaseResult.ofFail(4603, seatErr);
        }
        String scopeErr = checkOwnerScope(task.getOwnerUserId(), task.getOwnerOrgId());
        if (scopeErr != null) {
            return BaseResult.ofFail(403, scopeErr);
        }
        whCallTaskMapper.insert(task);
        Date now = new Date();
        for (WhCallTaskCustomer c : customerList) {
            c.setTaskId(task.getId());
            c.setDialStatus("PENDING");
            fillCustomerSource(c, task.getSourceType());
            // 保持原有「任务归属坐席」语义：手工模式下名单默认派给归属坐席
            if (c.getAssignUserId() == null) {
                c.setAssignUserId(task.getOwnerUserId());
                c.setAssignUserName(task.getOwnerUserName());
                c.setAssignTime(now);
            }
            c.setAttemptCount(0);
            c.setCreateTime(now);
            whCallTaskCustomerMapper.insert(c);
        }
        return BaseResult.ofSuccess(task);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<WhCallTask> update(WhCallTask task, List<WhCallTaskCustomer> customers) {
        if (task.getId() == null) {
            return BaseResult.ofFail(4600, "任务 ID 不能为空");
        }
        WhCallTask existing = whCallTaskMapper.selectById(task.getId());
        if (existing == null || (existing.getDeleteFlag() != null && existing.getDeleteFlag() == 1)) {
            return BaseResult.ofFail(4601, "任务不存在或已删除");
        }
        if (!canManage(existing)) {
            return BaseResult.ofFail(403, "无权操作该任务");
        }
        WhCallTask patch = new WhCallTask();
        patch.setId(task.getId());
        patch.setTaskName(task.getTaskName());
        patch.setSourceType(task.getSourceType());
        if (task.getOwnerUserId() != null) {
            String seatErr = checkSeatAuthorized(task.getOwnerUserId());
            if (seatErr != null) {
                return BaseResult.ofFail(4603, seatErr);
            }
            String scopeErr = checkOwnerScope(task.getOwnerUserId(), task.getOwnerOrgId());
            if (scopeErr != null) {
                return BaseResult.ofFail(403, scopeErr);
            }
        }
        patch.setOwnerUserId(task.getOwnerUserId());
        patch.setOwnerUserName(task.getOwnerUserName());
        patch.setOwnerOrgId(task.getOwnerOrgId());
        patch.setPlanTime(task.getPlanTime());
        patch.setRemark(task.getRemark());
        patch.setRemoveRestricted(task.getRemoveRestricted());
        patch.setDedupeByPhone(task.getDedupeByPhone());
        patch.setAssignMode(task.getAssignMode());
        patch.setAssignStrategy(task.getAssignStrategy());
        patch.setSkillGroupId(task.getSkillGroupId());
        patch.setRetryMax(task.getRetryMax());
        patch.setRetryIntervalSec(task.getRetryIntervalSec());
        patch.setRetryOnlyUnreached(task.getRetryOnlyUnreached());
        patch.setUpdateTime(new Date());
        if (customers != null) {
            if (customers.isEmpty()) {
                return BaseResult.ofFail(4602, "任务名单不能为空，请通过「指定联系人」添加号码");
            }
            LambdaQueryWrapper<WhCallTaskCustomer> oldWrapper = new LambdaQueryWrapper<>();
            oldWrapper.eq(WhCallTaskCustomer::getTaskId, task.getId());
            oldWrapper.eq(WhCallTaskCustomer::getDeleteFlag, 0);
            List<WhCallTaskCustomer> oldList = whCallTaskCustomerMapper.selectList(oldWrapper);
            Set<String> oldPhones = new HashSet<>();
            for (WhCallTaskCustomer old : oldList) {
                oldPhones.add(old.getPhone() == null ? "" : old.getPhone());
            }
            Set<String> newPhones = new HashSet<>();
            for (WhCallTaskCustomer c : customers) {
                newPhones.add(c.getPhone() == null ? "" : c.getPhone());
            }
            // 名单号码没变化时只更新任务信息，保留已拨进度
            if (oldPhones.size() != newPhones.size() || !oldPhones.containsAll(newPhones)) {
                // 旧名单逻辑删除后按新名单重建，拨号进度归零
                for (WhCallTaskCustomer old : oldList) {
                    WhCallTaskCustomer del = new WhCallTaskCustomer();
                    del.setId(old.getId());
                    del.setDeleteFlag(1);
                    whCallTaskCustomerMapper.updateById(del);
                }
                for (WhCallTaskCustomer c : customers) {
                    c.setTaskId(task.getId());
                    c.setDialStatus("PENDING");
                    fillCustomerSource(c, patch.getSourceType() != null
                            ? patch.getSourceType() : existing.getSourceType());
                    c.setAssignUserId(patch.getOwnerUserId() != null
                            ? patch.getOwnerUserId() : existing.getOwnerUserId());
                    c.setAssignUserName(patch.getOwnerUserName() != null
                            ? patch.getOwnerUserName() : existing.getOwnerUserName());
                    c.setAssignTime(new Date());
                    c.setAttemptCount(0);
                    c.setCreateTime(new Date());
                    c.setDeleteFlag(0);
                    whCallTaskCustomerMapper.insert(c);
                }
                patch.setTotalCount(customers.size());
                patch.setCalledCount(0);
                patch.setConnectedCount(0);
                patch.setPendingCount(customers.size());
                patch.setUnreachedCount(0);
                patch.setRetryPendingCount(0);
            }
        }
        whCallTaskMapper.updateById(patch);
        return BaseResult.ofSuccess(whCallTaskMapper.selectById(task.getId()));
    }

    /**
     * 当前登录用户，取不到时返回 null。
     *
     * @return 登录用户信息
     */
    private SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public BaseResult<WhCallTask> detail(Long id) {
        WhCallTask task = requireTask(id);
        if (task == null || !whDataScopeService.canViewTask(task)) {
            return BaseResult.ofFail(404, "任务不存在或无权限");
        }
        return BaseResult.ofSuccess(task);
    }

    @Override
    public BaseResult<List<WhCallTaskCustomer>> taskCustomers(Long taskId) {
        WhCallTask task = requireTask(taskId);
        if (task == null || !whDataScopeService.canViewTask(task)) {
            return BaseResult.ofFail(404, "任务不存在或无权限");
        }
        LambdaQueryWrapper<WhCallTaskCustomer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallTaskCustomer::getTaskId, taskId);
        wrapper.eq(WhCallTaskCustomer::getDeleteFlag, 0);
        return BaseResult.ofSuccess(whCallTaskCustomerMapper.selectList(wrapper));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Integer> close(Long id) {
        WhCallTask task = requireTask(id);
        if (task == null) {
            return BaseResult.ofFail(404, "任务不存在或已删除");
        }
        if (!canManage(task)) {
            return BaseResult.ofFail(403, "无权操作该任务");
        }
        if ("CLOSED".equals(task.getStatus())) {
            return BaseResult.ofSuccess(1);
        }
        task.setStatus("CLOSED");
        task.setUpdateTime(new Date());
        whCallTaskMapper.updateById(task);
        writeLog(task.getId(), null, "CLOSE", null, "CLOSED", null, null, "关闭任务", "MANUAL");
        return BaseResult.ofSuccess(1);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Integer> reopen(Long id) {
        WhCallTask task = requireTask(id);
        if (task == null) {
            return BaseResult.ofFail(404, "任务不存在或已删除");
        }
        if (!canManage(task)) {
            return BaseResult.ofFail(403, "无权操作该任务");
        }
        if (!"CLOSED".equals(task.getStatus())) {
            return BaseResult.ofFail(4702, "仅已关闭任务可以重新打开");
        }
        task.setStatus("PENDING");
        task.setPausedTime(null);
        task.setPauseReason(null);
        task.setNextDispatchTime(immediateDispatchTime());
        task.setUpdateTime(new Date());
        whCallTaskMapper.updateById(task);
        writeLog(task.getId(), null, "REOPEN", "CLOSED", "PENDING", null, null, "重新打开任务", "MANUAL");
        return BaseResult.ofSuccess(1);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> pause(Long id, String reason) {
        WhCallTask task = requireTask(id);
        if (task == null) {
            return BaseResult.ofFail(404, "任务不存在或已删除");
        }
        if (!canManage(task)) {
            return BaseResult.ofFail(403, "无权操作该任务");
        }
        if ("PAUSED".equals(task.getStatus())) {
            return BaseResult.ofSuccess(whTaskProgressSupport.progress(task));
        }
        if (!"PENDING".equals(task.getStatus()) && !"DIALING".equals(task.getStatus())) {
            return BaseResult.ofFail(4702, "当前任务状态不允许暂停");
        }
        Date now = new Date();
        String fromStatus = task.getStatus();
        UpdateWrapper<WhCallTask> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", id)
                .eq("status", fromStatus)
                .set("status", "PAUSED")
                .set("paused_time", now)
                .set("pause_reason", reason)
                .set("next_dispatch_time", null)
                .setSql("version = version + 1");
        int updated = whCallTaskMapper.update(null, wrapper);
        if (updated == 0) {
            return BaseResult.ofFail(4704, "任务状态已变化，请刷新后重试");
        }
        task.setStatus("PAUSED");
        task.setPausedTime(now);
        task.setPauseReason(reason);
        writeLog(id, null, "PAUSE", fromStatus, "PAUSED", null, null, reason, "MANUAL");
        return BaseResult.ofSuccess(whTaskProgressSupport.progress(task));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> resume(Long id) {
        WhCallTask task = requireTask(id);
        if (task == null) {
            return BaseResult.ofFail(404, "任务不存在或已删除");
        }
        if (!canManage(task)) {
            return BaseResult.ofFail(403, "无权操作该任务");
        }
        if (!"PAUSED".equals(task.getStatus())) {
            return BaseResult.ofFail(4702, "仅已暂停任务可以继续");
        }
        Date now = new Date();
        UpdateWrapper<WhCallTask> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", id)
                .eq("status", "PAUSED")
                .set("status", "PENDING")
                .set("next_dispatch_time", immediateDispatchTime())
                .setSql("version = version + 1");
        int updated = whCallTaskMapper.update(null, wrapper);
        if (updated == 0) {
            return BaseResult.ofFail(4704, "任务状态已变化，请刷新后重试");
        }
        task.setStatus("PENDING");
        task.setNextDispatchTime(immediateDispatchTime());
        writeLog(id, null, "RESUME", "PAUSED", "PENDING", null, null, "继续任务", "MANUAL");
        return BaseResult.ofSuccess(whTaskProgressSupport.progress(task));
    }

    @Override
    public BaseResult<Map<String, Object>> progress(Long id) {
        WhCallTask task = requireTask(id);
        if (task == null || !whDataScopeService.canViewTask(task)) {
            return BaseResult.ofFail(404, "任务不存在或无权限");
        }
        return BaseResult.ofSuccess(whTaskProgressSupport.progress(task));
    }

    @Override
    public BaseResult<Map<String, Object>> progressBatch(List<Long> taskIds) {
        List<Long> ids = taskIds == null ? new ArrayList<>() : taskIds;
        // 批量进度只回当前账号可见的任务，避免通过 id 枚举越权读取；无登录态（内部调用）不收敛
        if (!ids.isEmpty() && SecurityUtil.getUser() != null && !"ALL".equals(whDataScopeService.scope())) {
            LambdaQueryWrapper<WhCallTask> wrapper = new LambdaQueryWrapper<>();
            wrapper.in(WhCallTask::getId, ids);
            whDataScopeService.applyTaskScope(wrapper);
            List<Long> visible = new ArrayList<>();
            for (WhCallTask task : whCallTaskMapper.selectList(wrapper)) {
                visible.add(task.getId());
            }
            ids = visible;
        }
        Map<Long, Map<String, Object>> data = whTaskProgressSupport.batchProgress(ids);
        Map<String, Object> result = new LinkedHashMap<>();
        data.forEach((key, value) -> result.put(String.valueOf(key), value));
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<List<WhTaskProgressSnapshot>> progressTrend(Long id, Integer limit) {
        WhCallTask task = requireTask(id);
        if (task == null || !whDataScopeService.canViewTask(task)) {
            return BaseResult.ofFail(404, "任务不存在或无权限");
        }
        int size = limit == null || limit <= 0 ? 24 : Math.min(limit, 500);
        LambdaQueryWrapper<WhTaskProgressSnapshot> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhTaskProgressSnapshot::getTaskId, id)
                .eq(WhTaskProgressSnapshot::getDeleteFlag, 0)
                .orderByDesc(WhTaskProgressSnapshot::getSnapTime)
                .last("limit " + size);
        return BaseResult.ofSuccess(whTaskProgressSnapshotMapper.selectList(wrapper));
    }

    @Override
    public BaseResult<Integer> delete(Long id) {
        WhCallTask existing = requireTask(id);
        if (existing == null) {
            return BaseResult.ofFail(404, "任务不存在或已删除");
        }
        if (!canManage(existing)) {
            return BaseResult.ofFail(403, "无权操作该任务");
        }
        WhCallTask task = new WhCallTask();
        task.setId(id);
        task.setDeleteFlag(1);
        return BaseResult.ofSuccess(whCallTaskMapper.updateById(task));
    }

    /**
     * 立即派单时间：截断到秒，避免 MySQL DATETIME 对毫秒四舍五入后晚于当前时间，
     * 导致刚创建/重开/继续的任务被判为「未到派单时间」领不到名单。
     */
    private Date immediateDispatchTime() {
        return new Date((System.currentTimeMillis() / 1000L) * 1000L);
    }

    /**
     * 名单来源为非空列（手工建任务时前端可能不传），缺省跟随任务来源，兜底 MANUAL。
     */
    private void fillCustomerSource(WhCallTaskCustomer customer, String taskSource) {
        if (StringUtils.hasText(customer.getSourceType())) {
            return;
        }
        customer.setSourceType(StringUtils.hasText(taskSource) ? taskSource : "MANUAL");
    }

    /**
     * 读取未删除任务；不存在返回 null
     */
    private WhCallTask requireTask(Long id) {
        if (id == null) {
            return null;
        }
        WhCallTask task = whCallTaskMapper.selectById(id);
        if (task == null || (task.getDeleteFlag() != null && task.getDeleteFlag() == 1)) {
            return null;
        }
        return task;
    }

    /**
     * 任务操作权限：无登录上下文（定时任务/内部调用）放行；
     * 其余按数据范围判定，越权返回 403。
     */
    private boolean canManage(WhCallTask task) {
        SecurityUserInfo user = currentUser();
        if (user == null) {
            return true;
        }
        return whDataScopeService.canViewTask(task);
    }

    /**
     * 写任务流转日志
     */
    private void writeLog(Long taskId, Long customerId, String action, String fromStatus, String toStatus,
                          Long userId, String userName, String reason, String source) {
        SecurityUserInfo user = currentUser();
        WhTaskDispatchLog log = new WhTaskDispatchLog();
        log.setTaskId(taskId);
        log.setCustomerId(customerId);
        log.setAction(action);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setUserId(userId);
        log.setUserName(userName);
        log.setReason(reason);
        log.setSource(source);
        log.setOperatorId(user == null ? null : user.getUserId());
        log.setCreateTime(new Date());
        log.setDeleteFlag(0);
        if (user != null) {
            log.setTenantId(user.getTenantId());
        }
        whTaskDispatchLogMapper.insert(log);
    }
}
