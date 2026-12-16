package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhSeatMapper;
import com.huake.erp.wh.dao.mapper.WhSeatSkillRelMapper;
import com.huake.erp.wh.dao.mapper.WhSeatStateMapper;
import com.huake.erp.wh.dao.mapper.WhTaskDispatchLogMapper;
import com.huake.erp.wh.dao.mapper.WhTaskProgressSnapshotMapper;
import com.huake.erp.wh.entity.WhCallTask;
import com.huake.erp.wh.entity.WhCallTaskCustomer;
import com.huake.erp.wh.entity.WhPhoneAuth;
import com.huake.erp.wh.entity.WhSeat;
import com.huake.erp.wh.entity.WhSeatSkillRel;
import com.huake.erp.wh.entity.WhSeatState;
import com.huake.erp.wh.entity.WhTaskDispatchLog;
import com.huake.erp.wh.entity.WhTaskProgressSnapshot;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhTaskDispatchService;
import com.huake.erp.wh.service.support.WhDataScopeHelper;
import com.huake.erp.wh.service.support.WhTaskProgressSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * 任务执行闭环实现
 *
 * @author mcf
 * @since 2026-12-16
 */
@Service
public class WhTaskDispatchServiceImpl implements WhTaskDispatchService {

    private static final int MAX_ASSIGN_BATCH = 20000;

    private static final int UPDATE_CHUNK = 500;

    private static final String MANUAL = "MANUAL";

    private static final String AUTO = "AUTO";

    private static final String ROUND_ROBIN = "ROUND_ROBIN";

    private static final String LOAD_BALANCE = "LOAD_BALANCE";

    private static final String SKILL = "SKILL";

    @Resource
    private WhCallTaskMapper whCallTaskMapper;

    @Resource
    private WhCallTaskCustomerMapper whCallTaskCustomerMapper;

    @Resource
    private WhTaskDispatchLogMapper whTaskDispatchLogMapper;

    @Resource
    private WhTaskProgressSnapshotMapper whTaskProgressSnapshotMapper;

    @Resource
    private WhSeatMapper whSeatMapper;

    @Resource
    private WhSeatStateMapper whSeatStateMapper;

    @Resource
    private WhSeatSkillRelMapper whSeatSkillRelMapper;

    @Resource
    private WhPhoneAuthMapper whPhoneAuthMapper;

    @Resource
    private WhTaskProgressSupport whTaskProgressSupport;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> assign(Map<String, Object> body) {
        BaseResult<Map<String, Object>> disabled = loopDisabled();
        if (disabled != null) {
            return disabled;
        }
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        WhCallTask task = loadTask(toLong(params.get("taskId")));
        if (task == null) {
            return BaseResult.ofFail(4701, "任务不存在或已删除");
        }
        if (!canManage(task)) {
            return BaseResult.ofFail(4703, "无权操作该任务");
        }
        if ("CLOSED".equals(task.getStatus()) || "DONE".equals(task.getStatus())) {
            return BaseResult.ofFail(4702, "已关闭或已完成的任务不能分配");
        }
        String mode = upper(text(params.get("mode"), AUTO));
        String strategy = upper(text(params.get("strategy"), task.getAssignStrategy()));
        if (!StringUtils.hasText(strategy)) {
            strategy = LOAD_BALANCE;
        }
        boolean overwrite = bool(params.get("overwriteAssigned"), false);
        int batchSize = intVal(params.get("batchSize"), 0);
        List<Long> userIds = longs(params.get("userIds"));
        List<WhSeat> seats = resolveSeats(userIds, strategy, task, AUTO.equals(mode));
        if (seats.isEmpty()) {
            return BaseResult.ofFail(4703, "没有可分配的坐席，请先创建并启用坐席");
        }
        List<WhCallTaskCustomer> candidates = loadAssignCandidates(task.getId(), overwrite, batchSize);
        if (candidates.isEmpty()) {
            Map<String, Object> empty = new LinkedHashMap<>();
            empty.put("taskId", task.getId());
            empty.put("assigned", 0);
            empty.put("skipped", 0);
            empty.put("detail", new ArrayList<>());
            empty.put("unassignedRemain", countUnassigned(task.getId()));
            return BaseResult.ofSuccess(empty);
        }
        Map<Long, Long> loads = currentLoads(task.getId());
        Map<Long, List<Long>> plan = buildPlan(candidates, seats, strategy, loads);
        Date now = new Date();
        int assigned = 0;
        List<Map<String, Object>> detail = new ArrayList<>();
        for (Map.Entry<Long, List<Long>> entry : plan.entrySet()) {
            WhSeat seat = seatOf(seats, entry.getKey());
            if (seat == null || entry.getValue().isEmpty()) {
                continue;
            }
            assigned += applyAssign(entry.getValue(), seat, now);
            Map<String, Object> item = new LinkedHashMap<>(4);
            item.put("userId", String.valueOf(seat.getUserId()));
            item.put("userName", seatName(seat));
            item.put("count", entry.getValue().size());
            detail.add(item);
            writeLog(task.getId(), null, "ASSIGN", null, null, seat.getUserId(), seatName(seat),
                    "分配 " + entry.getValue().size() + " 条", AUTO.equals(mode) ? "AUTO" : "MANUAL");
        }
        UpdateWrapper<WhCallTask> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", task.getId())
                .set("assign_mode", mode)
                .set("assign_strategy", strategy)
                .set("skill_group_id", task.getSkillGroupId())
                .set("next_dispatch_time", now)
                .setSql("version = version + 1");
        whCallTaskMapper.update(null, wrapper);
        whTaskProgressSupport.refreshCounters(task.getId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("taskId", task.getId());
        result.put("assigned", assigned);
        result.put("skipped", Math.max(candidates.size() - assigned, 0));
        result.put("detail", detail);
        result.put("unassignedRemain", countUnassigned(task.getId()));
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<Map<String, Object>> preview(Map<String, Object> body) {
        BaseResult<Map<String, Object>> disabled = loopDisabled();
        if (disabled != null) {
            return disabled;
        }
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        WhCallTask task = loadTask(toLong(params.get("taskId")));
        if (task == null) {
            return BaseResult.ofFail(4701, "任务不存在或已删除");
        }
        if (!canManage(task)) {
            return BaseResult.ofFail(4703, "无权操作该任务");
        }
        String strategy = upper(text(params.get("strategy"), task.getAssignStrategy()));
        if (!StringUtils.hasText(strategy)) {
            strategy = LOAD_BALANCE;
        }
        int batchSize = intVal(params.get("batchSize"), 0);
        List<Long> userIds = longs(params.get("userIds"));
        List<WhSeat> seats = resolveSeats(userIds, strategy, task, true);
        if (seats.isEmpty()) {
            return BaseResult.ofFail(4703, "没有可分配的坐席，请先创建并启用坐席");
        }
        boolean overwrite = bool(params.get("overwriteAssigned"), false);
        List<WhCallTaskCustomer> candidates = loadAssignCandidates(task.getId(), overwrite, batchSize);
        Map<Long, List<Long>> plan = buildPlan(candidates, seats, strategy, currentLoads(task.getId()));
        List<Map<String, Object>> detail = new ArrayList<>();
        int planned = 0;
        for (Map.Entry<Long, List<Long>> entry : plan.entrySet()) {
            WhSeat seat = seatOf(seats, entry.getKey());
            if (seat == null || entry.getValue().isEmpty()) {
                continue;
            }
            planned += entry.getValue().size();
            Map<String, Object> item = new LinkedHashMap<>(4);
            item.put("userId", String.valueOf(seat.getUserId()));
            item.put("userName", seatName(seat));
            item.put("count", entry.getValue().size());
            detail.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("taskId", task.getId());
        result.put("assigned", planned);
        result.put("skipped", Math.max(candidates.size() - planned, 0));
        result.put("detail", detail);
        result.put("unassignedRemain", Math.max(countUnassigned(task.getId()) - planned, 0));
        return BaseResult.ofSuccess(result);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> pick(Map<String, Object> body) {
        BaseResult<Map<String, Object>> disabled = loopDisabled();
        if (disabled != null) {
            return disabled;
        }
        SecurityUserInfo user = currentUser();
        if (user == null || user.getUserId() == null) {
            return BaseResult.ofFail(4700, "登录状态已失效，请重新登录");
        }
        WhSeat seat = findSeat(user.getUserId());
        if (seat != null) {
            if ("DISABLED".equals(seat.getStatus())) {
                return BaseResult.ofFail(4703, "坐席已停用，无法领取名单");
            }
            WhSeatState state = findSeatState(seat.getId());
            boolean enforceOnline = "true".equalsIgnoreCase(whPlatformResolver.config("seat.enforce.online", "false"));
            if (enforceOnline && state != null && "OFFLINE".equals(state.getState())) {
                return BaseResult.ofFail(4707, "坐席未上线，请先上线后再领取");
            }
            int max = seat.getMaxConcurrent() == null || seat.getMaxConcurrent() <= 0 ? 1 : seat.getMaxConcurrent();
            int used = state == null || state.getConcurrencyUsed() == null ? 0 : state.getConcurrencyUsed();
            int inFlight = whCallTaskCustomerMapper.countDialingByUser(user.getUserId());
            if (used >= max || inFlight >= max) {
                return BaseResult.ofFail(4705, "已达并发上限（" + Math.max(used, inFlight) + "/" + max + "）");
            }
        }
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        Long taskId = toLong(params.get("taskId"));
        List<Long> taskIds = new ArrayList<>();
        if (taskId != null) {
            taskIds.add(taskId);
        } else {
            taskIds.addAll(whCallTaskCustomerMapper.listPickTaskIds(user.getUserId()));
        }
        if (taskIds.isEmpty()) {
            return BaseResult.ofFail(4705, "当前没有可拨打的名单");
        }
        int lockSeconds = intVal(whPlatformResolver.config("task.pick.lock.sec", "120"), 120);
        for (Long candidateTaskId : taskIds) {
            WhCallTask task = loadTask(candidateTaskId);
            if (task == null || !"PENDING".equals(task.getStatus()) && !"DIALING".equals(task.getStatus())) {
                continue;
            }
            if (task.getNextDispatchTime() != null && task.getNextDispatchTime().after(new Date())) {
                continue;
            }
            Long candidateId = whCallTaskCustomerMapper.selectPickCandidate(candidateTaskId, user.getUserId(), lockSeconds);
            if (candidateId == null) {
                continue;
            }
            if (whCallTaskCustomerMapper.claim(candidateId, user.getUserId(), user.getRealName(), lockSeconds) == 0) {
                continue;
            }
            if ("PENDING".equals(task.getStatus())) {
                UpdateWrapper<WhCallTask> tw = new UpdateWrapper<>();
                tw.eq("id", task.getId()).eq("status", "PENDING").set("status", "DIALING");
                whCallTaskMapper.update(null, tw);
            }
            WhCallTaskCustomer customer = whCallTaskCustomerMapper.selectById(candidateId);
            writeLog(task.getId(), candidateId, "PICK", "PENDING", "DIALING", user.getUserId(),
                    user.getRealName(), "坐席领取下一条", "MANUAL");
            whTaskProgressSupport.refreshCounters(task.getId());
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("customerId", candidateId);
            result.put("taskId", task.getId());
            result.put("taskName", task.getTaskName());
            if (customer != null) {
                result.put("customerName", customer.getCustomerName());
                result.put("contactName", customer.getContactName());
                result.put("phone", customer.getPhone());
                result.put("sourceType", customer.getSourceType());
                result.put("sourceId", customer.getSourceId());
                result.put("attemptCount", customer.getAttemptCount());
            }
            return BaseResult.ofSuccess(result);
        }
        return BaseResult.ofFail(4705, "当前没有可拨打的名单");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Integer> resetAssign(Long taskId) {
        BaseResult<Map<String, Object>> disabled = loopDisabled();
        if (disabled != null) {
            return BaseResult.ofFail(disabled.getCode(), disabled.getMsg());
        }
        WhCallTask task = loadTask(taskId);
        if (task == null) {
            return BaseResult.ofFail(4701, "任务不存在或已删除");
        }
        if (!canManage(task)) {
            return BaseResult.ofFail(4703, "无权操作该任务");
        }
        UpdateWrapper<WhCallTaskCustomer> wrapper = new UpdateWrapper<>();
        wrapper.eq("task_id", taskId)
                .eq("delete_flag", 0)
                .eq("dial_status", "PENDING")
                .isNotNull("assign_user_id")
                .set("assign_user_id", null)
                .set("assign_user_name", null)
                .set("assign_time", null)
                .set("lock_by", null)
                .set("lock_time", null);
        int updated = whCallTaskCustomerMapper.update(null, wrapper);
        writeLog(taskId, null, "ASSIGN", null, null, null, null, "回收未拨打名单 " + updated + " 条", "MANUAL");
        return BaseResult.ofSuccess(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> retry(Long taskId, Map<String, Object> body) {
        BaseResult<Map<String, Object>> disabled = loopDisabled();
        if (disabled != null) {
            return disabled;
        }
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        WhCallTask task = loadTask(taskId);
        if (task == null) {
            return BaseResult.ofFail(4701, "任务不存在或已删除");
        }
        if (!canManage(task)) {
            return BaseResult.ofFail(4703, "无权操作该任务");
        }
        int retryMax = intVal(params.get("maxRetry"), task.getRetryMax() == null ? 0 : task.getRetryMax());
        if (retryMax <= 0) {
            return BaseResult.ofFail(4702, "任务未开启重试，请先设置重试策略");
        }
        String scope = upper(text(params.get("scope"), "FILTER"));
        List<Long> customerIds = longs(params.get("customerIds"));
        List<String> failCodes = strings(params.get("failCodes"));
        boolean resetAttempt = bool(params.get("resetAttempt"), false);
        if ("IDS".equals(scope) && customerIds.isEmpty()) {
            return BaseResult.ofFail(4702, "请选择要重试的名单");
        }
        LambdaQueryWrapper<WhCallTaskCustomer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallTaskCustomer::getTaskId, taskId)
                .eq(WhCallTaskCustomer::getDeleteFlag, 0)
                .eq(WhCallTaskCustomer::getDialStatus, "UNREACHED");
        if ("IDS".equals(scope)) {
            wrapper.in(WhCallTaskCustomer::getId, customerIds);
        } else if ("FILTER".equals(scope) && !failCodes.isEmpty()) {
            wrapper.in(WhCallTaskCustomer::getFailCode, failCodes);
        }
        Long totalMatched = whCallTaskCustomerMapper.selectCount(wrapper);
        if (!resetAttempt) {
            wrapper.lt(WhCallTaskCustomer::getAttemptCount, retryMax);
        }
        List<WhCallTaskCustomer> list = whCallTaskCustomerMapper.selectList(wrapper);
        boolean immediate = "IDS".equals(scope);
        Date now = new Date();
        int interval = task.getRetryIntervalSec() == null ? 1800 : task.getRetryIntervalSec();
        Map<Long, Boolean> autoSeatOffline = new HashMap<>();
        int requeued = 0;
        for (WhCallTaskCustomer customer : list) {
            boolean clearAssign = false;
            if (AUTO.equals(task.getAssignMode()) && customer.getAssignUserId() != null) {
                Boolean offline = autoSeatOffline.computeIfAbsent(customer.getAssignUserId(), this::isSeatOffline);
                clearAssign = Boolean.TRUE.equals(offline);
            }
            Date nextRetry = immediate ? now
                    : new Date((customer.getLastAttemptTime() == null ? now.getTime() : customer.getLastAttemptTime().getTime())
                    + interval * 1000L);
            UpdateWrapper<WhCallTaskCustomer> uw = new UpdateWrapper<>();
            uw.eq("id", customer.getId())
                    .set("dial_status", "PENDING")
                    .set("next_retry_time", nextRetry)
                    .set("fail_code", null)
                    .set("lock_by", null)
                    .set("lock_time", null);
            if (resetAttempt) {
                uw.set("attempt_count", 0);
            }
            if (clearAssign) {
                uw.set("assign_user_id", null).set("assign_user_name", null).set("assign_time", null);
            }
            requeued += whCallTaskCustomerMapper.update(null, uw);
        }
        writeLog(taskId, null, "RETRY", "UNREACHED", "PENDING", null, null,
                "手动重试 " + requeued + " 条", "MANUAL");
        whTaskProgressSupport.refreshCounters(taskId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("requeued", requeued);
        result.put("skipped", Math.max(totalMatched - requeued, 0));
        Map<String, Object> reasons = new LinkedHashMap<>();
        reasons.put("已达最大重试次数或已接通", Math.max(totalMatched - requeued, 0));
        result.put("skippedReason", reasons);
        return BaseResult.ofSuccess(result);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<WhCallTask> updateRetryPolicy(Long taskId, Map<String, Object> body) {
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        WhCallTask task = loadTask(taskId);
        if (task == null) {
            return BaseResult.ofFail(4701, "任务不存在或已删除");
        }
        if (!canManage(task)) {
            return BaseResult.ofFail(4703, "无权操作该任务");
        }
        int retryMax = intVal(params.get("retryMax"), task.getRetryMax() == null ? 0 : task.getRetryMax());
        int interval = intVal(params.get("retryIntervalSec"),
                task.getRetryIntervalSec() == null ? 1800 : task.getRetryIntervalSec());
        int onlyUnreached = intVal(params.get("retryOnlyUnreached"),
                task.getRetryOnlyUnreached() == null ? 1 : task.getRetryOnlyUnreached());
        if (retryMax < 0 || retryMax > 10) {
            return BaseResult.ofFail(4702, "最大重试次数需在 0-10 之间");
        }
        if (interval < 0) {
            return BaseResult.ofFail(4702, "重试间隔不能为负数");
        }
        UpdateWrapper<WhCallTask> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", taskId)
                .set("retry_max", retryMax)
                .set("retry_interval_sec", interval)
                .set("retry_only_unreached", onlyUnreached == 0 ? 0 : 1);
        whCallTaskMapper.update(null, wrapper);
        writeLog(taskId, null, "RETRY", null, null, null, null,
                "重试策略：最大 " + retryMax + " 次，间隔 " + interval + " 秒", "MANUAL");
        return BaseResult.ofSuccess(whCallTaskMapper.selectById(taskId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int scanRetry() {
        LambdaQueryWrapper<WhCallTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallTask::getDeleteFlag, 0)
                .in(WhCallTask::getStatus, "PENDING", "DIALING", "PAUSED");
        List<WhCallTask> tasks = whCallTaskMapper.selectList(wrapper);
        int handled = 0;
        Date now = new Date();
        int timeoutSeconds = intVal(whPlatformResolver.config("task.dialing.timeout.sec", "600"), 600);
        for (WhCallTask task : tasks) {
            int retryMax = task.getRetryMax() == null ? 0 : task.getRetryMax();
            int interval = task.getRetryIntervalSec() == null ? 1800 : task.getRetryIntervalSec();
            Date nextRetry = retryMax > 0 ? new Date(now.getTime() + interval * 1000L) : null;
            int timedOut = whCallTaskCustomerMapper.markDialingTimeout(task.getId(), timeoutSeconds, nextRetry);
            int requeued = 0;
            if (retryMax > 0) {
                UpdateWrapper<WhCallTaskCustomer> rw = new UpdateWrapper<>();
                rw.eq("task_id", task.getId())
                        .eq("delete_flag", 0)
                        .eq("dial_status", "UNREACHED")
                        .isNotNull("next_retry_time")
                        .le("next_retry_time", now)
                        .lt("attempt_count", retryMax)
                        .set("dial_status", "PENDING")
                        .set("next_retry_time", null)
                        .set("lock_by", null)
                        .set("lock_time", null);
                requeued = whCallTaskCustomerMapper.update(null, rw);
            }
            UpdateWrapper<WhCallTaskCustomer> terminal = new UpdateWrapper<>();
            terminal.eq("task_id", task.getId())
                    .eq("delete_flag", 0)
                    .eq("dial_status", "UNREACHED")
                    .isNotNull("next_retry_time")
                    .ge("attempt_count", retryMax)
                    .set("next_retry_time", null);
            whCallTaskCustomerMapper.update(null, terminal);
            if (timedOut > 0 || requeued > 0) {
                handled += timedOut + requeued;
                writeLog(task.getId(), null, "RETRY", "UNREACHED", "PENDING", null, null,
                        "扫描重试：超时 " + timedOut + " 条，到点重置 " + requeued + " 条", "SYSTEM");
                whTaskProgressSupport.refreshCounters(task.getId());
            }
        }
        return handled;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int snapshotProgress() {
        LambdaQueryWrapper<WhCallTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallTask::getDeleteFlag, 0)
                .in(WhCallTask::getStatus, "PENDING", "DIALING", "PAUSED");
        List<WhCallTask> tasks = whCallTaskMapper.selectList(wrapper);
        Date snapTime = truncateToTenMinutes(new Date());
        int count = 0;
        for (WhCallTask task : tasks) {
            Map<String, Object> progress = whTaskProgressSupport.progress(task);
            LambdaQueryWrapper<WhTaskProgressSnapshot> sw = new LambdaQueryWrapper<>();
            sw.eq(WhTaskProgressSnapshot::getTaskId, task.getId())
                    .eq(WhTaskProgressSnapshot::getSnapTime, snapTime)
                    .eq(WhTaskProgressSnapshot::getDeleteFlag, 0)
                    .last("limit 1");
            WhTaskProgressSnapshot snapshot = whTaskProgressSnapshotMapper.selectOne(sw);
            boolean insert = snapshot == null;
            if (insert) {
                snapshot = new WhTaskProgressSnapshot();
                snapshot.setTaskId(task.getId());
                snapshot.setSnapTime(snapTime);
                snapshot.setDeleteFlag(0);
            }
            snapshot.setTotalCount((int) WhTaskProgressSupport.num(progress.get("total")));
            snapshot.setPendingCount((int) WhTaskProgressSupport.num(progress.get("pending")));
            snapshot.setRetryPendingCount((int) WhTaskProgressSupport.num(progress.get("retryPending")));
            snapshot.setConnectedCount((int) WhTaskProgressSupport.num(progress.get("connected")));
            snapshot.setUnreachedCount((int) WhTaskProgressSupport.num(progress.get("unreached")));
            snapshot.setCalledCount((int) (WhTaskProgressSupport.num(progress.get("total"))
                    - WhTaskProgressSupport.num(progress.get("pending"))
                    - WhTaskProgressSupport.num(progress.get("retryPending"))));
            Object connectRate = progress.get("connectRate");
            snapshot.setConnectRate(connectRate instanceof BigDecimal ? (BigDecimal) connectRate : BigDecimal.ZERO);
            if (insert) {
                whTaskProgressSnapshotMapper.insert(snapshot);
            } else {
                whTaskProgressSnapshotMapper.updateById(snapshot);
            }
            whTaskProgressSupport.refreshCounters(task.getId());
            count++;
        }
        return count;
    }

    // ------------------------------------------------------------------
    // 内部工具
    // ------------------------------------------------------------------

    private BaseResult<Map<String, Object>> loopDisabled() {
        if ("true".equalsIgnoreCase(whPlatformResolver.config("task.loop.enabled", "true"))) {
            return null;
        }
        return BaseResult.ofFail(4706, "任务执行闭环功能未开启");
    }

    private WhCallTask loadTask(Long taskId) {
        if (taskId == null) {
            return null;
        }
        WhCallTask task = whCallTaskMapper.selectById(taskId);
        if (task == null || (task.getDeleteFlag() != null && task.getDeleteFlag() == 1)) {
            return null;
        }
        return task;
    }

    private SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
            return null;
        }
    }

    private boolean canManage(WhCallTask task) {
        SecurityUserInfo user = currentUser();
        if (user == null) {
            return true;
        }
        if (!"SELF".equals(WhDataScopeHelper.currentScope())) {
            return true;
        }
        return user.getUserId() != null && user.getUserId().equals(task.getOwnerUserId());
    }

    private List<WhSeat> resolveSeats(List<Long> userIds, String strategy, WhCallTask task, boolean autoMode) {
        List<WhSeat> result = new ArrayList<>();
        if (userIds != null && !userIds.isEmpty()) {
            for (Long userId : userIds) {
                WhSeat seat = findSeat(userId);
                result.add(seat != null ? seat : fallbackSeat(userId));
            }
        } else {
            LambdaQueryWrapper<WhSeat> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhSeat::getDeleteFlag, 0)
                    .eq(WhSeat::getStatus, "ENABLED")
                    .orderByAsc(WhSeat::getId);
            result.addAll(whSeatMapper.selectList(wrapper));
            if (result.isEmpty()) {
                result.addAll(fallbackSeats());
            }
            if (autoMode && LOAD_BALANCE.equals(strategy)) {
                List<WhSeat> online = new ArrayList<>();
                for (WhSeat seat : result) {
                    if ("IDLE".equals(seat.getWorkStatus()) || "TALKING".equals(seat.getWorkStatus())) {
                        online.add(seat);
                    }
                }
                if (!online.isEmpty()) {
                    result = online;
                }
            }
        }
        if (SKILL.equals(strategy) && task.getSkillGroupId() != null) {
            List<WhSeatSkillRel> rels = whSeatSkillRelMapper.selectList(new LambdaQueryWrapper<WhSeatSkillRel>()
                    .eq(WhSeatSkillRel::getSkillGroupId, task.getSkillGroupId())
                    .eq(WhSeatSkillRel::getDeleteFlag, 0));
            Set<Long> allowed = new HashSet<>();
            for (WhSeatSkillRel rel : rels) {
                allowed.add(rel.getSeatId());
            }
            List<WhSeat> matched = new ArrayList<>();
            for (WhSeat seat : result) {
                if (seat.getId() != null && allowed.contains(seat.getId())) {
                    matched.add(seat);
                }
            }
            if (!matched.isEmpty()) {
                result = matched;
            }
        }
        Map<Long, WhSeat> unique = new LinkedHashMap<>();
        for (WhSeat seat : result) {
            if (seat != null && seat.getUserId() != null) {
                unique.putIfAbsent(seat.getUserId(), seat);
            }
        }
        return new ArrayList<>(unique.values());
    }

    private WhSeat fallbackSeat(Long userId) {
        LambdaQueryWrapper<WhPhoneAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPhoneAuth::getUserId, userId)
                .eq(WhPhoneAuth::getAuthStatus, 1)
                .eq(WhPhoneAuth::getDeleteFlag, 0)
                .last("limit 1");
        List<WhPhoneAuth> auths = whPhoneAuthMapper.selectList(wrapper);
        WhSeat seat = new WhSeat();
        seat.setUserId(userId);
        seat.setSeatName(auths.isEmpty() ? String.valueOf(userId) : auths.get(0).getUserName());
        seat.setMaxConcurrent(1);
        seat.setStatus("ENABLED");
        return seat;
    }

    private List<WhSeat> fallbackSeats() {
        LambdaQueryWrapper<WhPhoneAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPhoneAuth::getAuthStatus, 1)
                .eq(WhPhoneAuth::getDeleteFlag, 0)
                .orderByAsc(WhPhoneAuth::getId);
        List<WhPhoneAuth> auths = whPhoneAuthMapper.selectList(wrapper);
        List<WhSeat> seats = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (WhPhoneAuth auth : auths) {
            if (auth.getUserId() == null || !seen.add(auth.getUserId())) {
                continue;
            }
            WhSeat seat = new WhSeat();
            seat.setUserId(auth.getUserId());
            seat.setSeatName(auth.getUserName());
            seat.setMaxConcurrent(1);
            seat.setStatus("ENABLED");
            seats.add(seat);
        }
        return seats;
    }

    private List<WhCallTaskCustomer> loadAssignCandidates(Long taskId, boolean overwrite, int batchSize) {
        LambdaQueryWrapper<WhCallTaskCustomer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallTaskCustomer::getTaskId, taskId)
                .eq(WhCallTaskCustomer::getDeleteFlag, 0)
                .eq(WhCallTaskCustomer::getDialStatus, "PENDING");
        if (!overwrite) {
            wrapper.isNull(WhCallTaskCustomer::getAssignUserId);
        }
        wrapper.orderByAsc(WhCallTaskCustomer::getNextRetryTime)
                .orderByAsc(WhCallTaskCustomer::getId);
        int limit = batchSize > 0 ? Math.min(batchSize, MAX_ASSIGN_BATCH) : MAX_ASSIGN_BATCH;
        wrapper.last("limit " + limit);
        return whCallTaskCustomerMapper.selectList(wrapper);
    }

    private Map<Long, Long> currentLoads(Long taskId) {
        Map<Long, Long> loads = new HashMap<>();
        for (Map<String, Object> row : whCallTaskCustomerMapper.countByUser(taskId)) {
            Object userId = row.get("userId");
            if (userId == null) {
                continue;
            }
            long load = WhTaskProgressSupport.num(row.get("pending")) + WhTaskProgressSupport.num(row.get("dialing"));
            loads.put(Long.parseLong(userId.toString()), load);
        }
        return loads;
    }

    private Map<Long, List<Long>> buildPlan(List<WhCallTaskCustomer> candidates, List<WhSeat> seats,
                                            String strategy, Map<Long, Long> loads) {
        Map<Long, List<Long>> plan = new LinkedHashMap<>();
        for (WhSeat seat : seats) {
            plan.put(seat.getUserId(), new ArrayList<>());
        }
        if (ROUND_ROBIN.equals(strategy)) {
            for (int i = 0; i < candidates.size(); i++) {
                plan.get(seats.get(i % seats.size()).getUserId()).add(candidates.get(i).getId());
            }
            return plan;
        }
        PriorityQueue<SeatLoad> queue = new PriorityQueue<>(Comparator
                .comparingLong(SeatLoad::getLoad)
                .thenComparingInt(SeatLoad::getIndex));
        for (int i = 0; i < seats.size(); i++) {
            Long userId = seats.get(i).getUserId();
            queue.add(new SeatLoad(i, loads.getOrDefault(userId, 0L)));
        }
        for (WhCallTaskCustomer candidate : candidates) {
            SeatLoad min = queue.poll();
            plan.get(seats.get(min.getIndex()).getUserId()).add(candidate.getId());
            min.setLoad(min.getLoad() + 1);
            queue.add(min);
        }
        return plan;
    }

    private int applyAssign(List<Long> ids, WhSeat seat, Date now) {
        int updated = 0;
        for (int i = 0; i < ids.size(); i += UPDATE_CHUNK) {
            List<Long> chunk = ids.subList(i, Math.min(i + UPDATE_CHUNK, ids.size()));
            UpdateWrapper<WhCallTaskCustomer> wrapper = new UpdateWrapper<>();
            wrapper.in("id", chunk)
                    .set("assign_user_id", seat.getUserId())
                    .set("assign_user_name", seatName(seat))
                    .set("assign_time", now)
                    .set("lock_by", null)
                    .set("lock_time", null);
            updated += whCallTaskCustomerMapper.update(null, wrapper);
        }
        return updated;
    }

    private long countUnassigned(Long taskId) {
        LambdaQueryWrapper<WhCallTaskCustomer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhCallTaskCustomer::getTaskId, taskId)
                .eq(WhCallTaskCustomer::getDeleteFlag, 0)
                .eq(WhCallTaskCustomer::getDialStatus, "PENDING")
                .isNull(WhCallTaskCustomer::getAssignUserId);
        return whCallTaskCustomerMapper.selectCount(wrapper);
    }

    private WhSeat findSeat(Long userId) {
        LambdaQueryWrapper<WhSeat> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhSeat::getUserId, userId)
                .eq(WhSeat::getDeleteFlag, 0)
                .last("limit 1");
        return whSeatMapper.selectOne(wrapper);
    }

    private WhSeatState findSeatState(Long seatId) {
        LambdaQueryWrapper<WhSeatState> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhSeatState::getSeatId, seatId)
                .eq(WhSeatState::getDeleteFlag, 0)
                .last("limit 1");
        return whSeatStateMapper.selectOne(wrapper);
    }

    private boolean isSeatOffline(Long userId) {
        WhSeat seat = findSeat(userId);
        if (seat == null) {
            return true;
        }
        if ("DISABLED".equals(seat.getStatus())) {
            return true;
        }
        WhSeatState state = findSeatState(seat.getId());
        return state == null || "OFFLINE".equals(state.getState());
    }

    private WhSeat seatOf(List<WhSeat> seats, Long userId) {
        for (WhSeat seat : seats) {
            if (userId != null && userId.equals(seat.getUserId())) {
                return seat;
            }
        }
        return null;
    }

    private String seatName(WhSeat seat) {
        return StringUtils.hasText(seat.getSeatName()) ? seat.getSeatName() : seat.getUserName();
    }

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
        if (user != null && user.getTenantId() != null) {
            log.setTenantId(user.getTenantId());
        }
        whTaskDispatchLogMapper.insert(log);
    }

    private static Date truncateToTenMinutes(Date date) {
        long millis = date.getTime();
        return new Date(millis - millis % (10 * 60 * 1000L));
    }

    private static String text(Object value, String defaultValue) {
        if (value == null || !StringUtils.hasText(value.toString())) {
            return defaultValue;
        }
        return value.toString().trim();
    }

    private static String upper(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }

    private static Long toLong(Object value) {
        if (value == null || !StringUtils.hasText(value.toString())) {
            return null;
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int intVal(Object value, int defaultValue) {
        if (value == null || !StringUtils.hasText(value.toString())) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static boolean bool(Object value, boolean defaultValue) {
        if (value == null || !StringUtils.hasText(value.toString())) {
            return defaultValue;
        }
        String text = value.toString().trim();
        return "true".equalsIgnoreCase(text) || "1".equals(text);
    }

    private static List<Long> longs(Object value) {
        List<Long> result = new ArrayList<>();
        if (value instanceof List) {
            for (Object item : (List<?>) value) {
                Long id = toLong(item);
                if (id != null) {
                    result.add(id);
                }
            }
        } else {
            Long id = toLong(value);
            if (id != null) {
                result.add(id);
            }
        }
        return result;
    }

    private static List<String> strings(Object value) {
        List<String> result = new ArrayList<>();
        if (value instanceof List) {
            for (Object item : (List<?>) value) {
                if (item != null && StringUtils.hasText(item.toString())) {
                    result.add(item.toString().trim());
                }
            }
        } else if (value != null && StringUtils.hasText(value.toString())) {
            result.add(value.toString().trim());
        }
        return result;
    }

    /**
     * 负载排序辅助：坐席下标 + 当前未完成名单数
     */
    private static final class SeatLoad {
        private final int index;
        private long load;

        private SeatLoad(int index, long load) {
            this.index = index;
            this.load = load;
        }

        private int getIndex() {
            return index;
        }

        private long getLoad() {
            return load;
        }

        private void setLoad(long load) {
            this.load = load;
        }
    }
}
