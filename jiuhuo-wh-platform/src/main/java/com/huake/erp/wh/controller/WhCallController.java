package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.auth.WhAdminGuard;
import com.huake.erp.wh.platform.WhPlatformFactory;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhBillingService;
import com.huake.erp.wh.service.WhLineRoutingService;
import com.huake.erp.wh.service.WhRestrictedPhoneService;
import com.huake.erp.wh.support.WhCallEndGuard;
import com.huake.erp.wh.support.WhCallNoGenerator;
import com.huake.erp.wh.support.WhPhoneUtil;
import com.huake.erp.wh.support.WhTargetType;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskCustomerMapper;
import com.huake.erp.wh.dao.mapper.WhCallTaskMapper;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhCallTask;
import com.huake.erp.wh.entity.WhCallTaskCustomer;
import com.huake.erp.wh.entity.WhPhoneAuth;
import com.huake.erp.wh.entity.WhRestrictedPhone;
import com.huake.erp.wh.entity.WhSeat;
import com.huake.erp.wh.entity.WhSeatState;
import com.huake.erp.wh.entity.WhTranscript;
import com.huake.erp.wh.platform.WhCallPlatform;
import com.huake.erp.wh.service.WhSeatService;
import com.huake.erp.wh.service.WhPostcallService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼发起与通话过程控制 Controller
 * 覆盖需求 F1（多端外呼发起）、F3（档案内直呼）、F9（公共外呼）
 *
 * @author mcf
 * @since 2026-11-14
 */
@RestController
@RequestMapping("/wh/call")
@Api(tags = "外呼-呼叫控制")
@lombok.extern.slf4j.Slf4j
public class WhCallController {

    private static final String STATUS_DIALING = "DIALING";

    private static final String STATUS_CONNECTED = "CONNECTED";

    /** 通话编号冲突时的最大重试次数 */
    private static final int MAX_CALL_NO_RETRY = 3;

    @Resource
    private WhCallNoGenerator whCallNoGenerator;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhPhoneAuthMapper whPhoneAuthMapper;

    @Resource
    private WhConfigMapper whConfigMapper;

    @Resource
    private WhTranscriptMapper whTranscriptMapper;

    @Resource
    private WhCallTaskCustomerMapper whCallTaskCustomerMapper;

    @Resource
    private WhCallTaskMapper whCallTaskMapper;

    @Resource
    private WhSeatService whSeatService;

    @Resource
    private WhPlatformFactory whPlatformFactory;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    @Resource
    private WhBillingService whBillingService;

    @Resource
    private WhLineRoutingService whLineRoutingService;

    @Resource
    private WhRestrictedPhoneService whRestrictedPhoneService;

    @Resource
    private WhPostcallService whPostcallService;

    @Resource
    private WhAdminGuard whAdminGuard;

    @PostMapping("/start")
    @ApiOperation("发起外呼（回拨式，先呼坐席再转呼客户）")
    public BaseResult<Map<String, Object>> start(@RequestBody Map<String, Object> body) {
        SecurityUserInfo user = currentUser();
        if (user == null) {
            return BaseResult.ofFail(4600, "登录状态已失效，请重新登录后再发起外呼");
        }
        Long userId = user.getUserId();

        // 校验电话授权（需求 F7：仅被授权员工可发起外呼）
        WhPhoneAuth auth = null;
        if (userId != null) {
            LambdaQueryWrapper<WhPhoneAuth> authWrapper = new LambdaQueryWrapper<>();
            authWrapper.eq(WhPhoneAuth::getUserId, userId)
                    .eq(WhPhoneAuth::getAuthStatus, 1)
                    .eq(WhPhoneAuth::getDeleteFlag, 0)
                    .last("limit 1");
            auth = whPhoneAuthMapper.selectOne(authWrapper);
        }
        if (auth == null) {
            return BaseResult.ofFail(4600, "当前账号未获外呼电话授权，请先在【外呼管理-电话授权】中开通");
        }

        // 坐席维度校验：停用坐席禁止拨号；seat.enforce.online=true 时必须先上线；并发受 max_concurrent 限制
        WhSeat seat = whSeatService.findByUserId(userId);
        if (seat != null) {
            if ("DISABLED".equals(seat.getStatus())) {
                return BaseResult.ofFail(4600, "当前坐席已停用，请联系管理员启用后再拨号");
            }
            WhSeatState seatState = whSeatService.getState(seat.getId());
            String workState = seatState == null ? null : seatState.getState();
            // 小休表示主动不参与接单，禁止发起外呼；必须先切回上线
            if ("BREAK".equals(workState)) {
                return BaseResult.ofFail(4803, "小休中禁止发起外呼，请先切换为上线");
            }
            boolean enforceOnline = "true".equalsIgnoreCase(configValue("seat.enforce.online", "false"));
            if (enforceOnline && (seatState == null || "OFFLINE".equals(workState))) {
                return BaseResult.ofFail(4600, "坐席未上线，请先在工作台切换为「空闲」后再拨号");
            }
            // 未强制上线时拨号自动上线，保证 OFFLINE→IDLE→RINGING 的状态流转合法
            if (seatState == null || "OFFLINE".equals(workState)) {
                whSeatService.systemState(seat.getId(), "IDLE", null, null, "拨号自动上线");
            }
            int maxConcurrent = seat.getMaxConcurrent() == null || seat.getMaxConcurrent() <= 0
                    ? 1 : seat.getMaxConcurrent();
            int usedConcurrent = seatState == null || seatState.getConcurrencyUsed() == null
                    ? 0 : seatState.getConcurrencyUsed();
            if (usedConcurrent >= maxConcurrent) {
                return BaseResult.ofFail(4600, "已达坐席并发上限（" + usedConcurrent + "/" + maxConcurrent + "）");
            }
        }

        // 资金校验：仅在拨号入口拦截欠费超额；通话中途不做任何余额判断，不会因余额不足断线
        Long dialTenantId = whPlatformResolver.currentTenantId();
        String arrearsBlock = dialTenantId == null ? null : whBillingService.checkDialable(dialTenantId);
        if (arrearsBlock != null) {
            return BaseResult.ofFail(4600, arrearsBlock);
        }

        String rawPhone = str(body.get("calleePhone"));
        if (rawPhone == null || rawPhone.trim().isEmpty()) {
            return BaseResult.ofFail(4600, "被叫号码不能为空");
        }
        // 号码格式校验：脏数据不再落库为 INVALID 记录
        String calleePhone = normalizePhone(rawPhone);
        if (calleePhone == null) {
            return BaseResult.ofFail(4600, "呼叫号码格式不正确，请输入 11 位手机号或带区号的固话/400 号码");
        }

        // 受限电话校验：BLOCK 直接拒绝；WARN 需坐席二次确认（forceRestricted=true）后才放行
        WhRestrictedPhone restricted = whRestrictedPhoneService.findActiveByPhone(calleePhone);
        if (restricted != null) {
            Map<String, Object> strategy = whRestrictedPhoneService.strategyInfo();
            boolean block = "BLOCK".equals(strategy.get("strategy"));
            boolean force = body.get("forceRestricted") != null
                    && Boolean.parseBoolean(body.get("forceRestricted").toString());
            if (block || !force) {
                String reason = restricted.getRestrictReason();
                String message = "该号码已在受限电话名单（" + WhPhoneUtil.mask(calleePhone) + "）"
                        + (reason == null || reason.trim().isEmpty() ? "" : "，原因：" + reason)
                        + (block
                        ? "；当前策略为「直接拦截」，如需外呼请先在受限电话中解除限制"
                        : "；当前策略为「提醒后可强制拨」，确认继续将强制发起外呼");
                return BaseResult.ofFail(block ? 4605 : 4604, message);
            }
        }

        // 线路选路：总开关 line.routing.enabled 默认 false，关闭时完全走原有解析
        WhLineRoutingService.RouteResult route = null;
        if (dialTenantId != null && whLineRoutingService.enabled(dialTenantId)) {
            Long routeTaskId = toLong(body.get("taskId"));
            Long routeTaskCustomerId = toLong(body.get("taskCustomerId"));
            if (routeTaskId == null && routeTaskCustomerId != null) {
                WhCallTaskCustomer taskCustomer = whCallTaskCustomerMapper.selectById(routeTaskCustomerId);
                routeTaskId = taskCustomer == null ? null : taskCustomer.getTaskId();
            }
            try {
                route = whLineRoutingService.resolve(dialTenantId, user.getOrgId(), userId,
                        routeTaskId, toLong(body.get("lineId")));
            } catch (IllegalStateException e) {
                return BaseResult.ofFail(4606, e.getMessage());
            }
            if (route.getLine() != null && !route.isAvailable()) {
                return BaseResult.ofFail(4606, route.getMessage());
            }
        }
        String displayPhone = route != null && route.getLine() != null && route.getDefaultNumber() != null
                ? route.getDefaultNumber() : auth.getDisplayPhone();

        // 任务回挂：优先取前端传的 taskId / taskCustomerId，补齐 G1（通话记录可追溯所属任务）
        Long taskCustomerId = toLong(body.get("taskCustomerId"));
        WhCallTaskCustomer taskCustomer = taskCustomerId == null ? null : whCallTaskCustomerMapper.selectById(taskCustomerId);
        Long callTaskId = toLong(body.get("taskId"));
        if (callTaskId == null && taskCustomer != null) {
            callTaskId = taskCustomer.getTaskId();
        }
        WhCallTask callTask = callTaskId == null ? null : whCallTaskMapper.selectById(callTaskId);
        if (callTask == null) {
            callTaskId = null;
        }

        Date now = new Date();
        WhCallRecord record = new WhCallRecord();
        record.setCallTime(now);
        record.setCallerUserId(userId);
        record.setCallerUserName(user.getRealName());
        record.setCallerPhone(displayPhone);
        record.setCallerOrgId(user.getOrgId());
        record.setCalleeName(str(body.get("calleeName")));
        record.setCalleePhone(calleePhone);
        record.setTargetCompany(str(body.get("targetCompany")));
        record.setTargetType(WhTargetType.normalize(str(body.get("targetType"))));
        record.setTargetId(toLong(body.get("targetId")));
        record.setTaskId(callTaskId);
        record.setTaskName(callTask == null ? null : callTask.getTaskName());
        record.setDurationSec(0);
        record.setFee(BigDecimal.ZERO);
        record.setStatus(STATUS_DIALING);
        record.setRemark("回拨式外呼：平台先呼叫坐席 " + displayPhone + "，接听后转呼客户 " + calleePhone);
        WhCallPlatform platform = whPlatformFactory.current();
        record.setPlatformType(platform.type());
        if (route != null && route.getLine() != null) {
            record.setLineId(route.getLine().getId());
            record.setLineCode(route.getLine().getLineCode());
            record.setRouteMode(route.getRouteMode());
        }
        insertWithCallNoRetry(record);

        // 通过线路平台发起呼叫（联调模式直接受理，真实线路失败时落失败状态并提示原因）
        WhCallPlatform.DialRequest dialRequest = new WhCallPlatform.DialRequest();
        dialRequest.setCallNo(record.getCallNo());
        dialRequest.setRecordId(record.getId());
        dialRequest.setCallerPhone(displayPhone);
        dialRequest.setCalleePhone(calleePhone);
        dialRequest.setRecordingPrompt(recordingPromptEnabled() ? "本通话将被录音，用于服务质量与事实核对" : "");
        WhCallPlatform.DialResult dialResult = platform.dial(dialRequest);
        if (!dialResult.isAccepted()) {
            record.setStatus("INVALID");
            record.setRemark("外呼平台呼叫失败：" + dialResult.getMessage());
            whCallRecordMapper.updateById(record);
            return BaseResult.ofFail(4600, "外呼平台呼叫失败：" + dialResult.getMessage());
        }
        record.setPlatformCallId(dialResult.getPlatformCallId());
        whCallRecordMapper.updateById(record);

        // 若来自外呼任务名单，回写名单拨打状态与归属坐席
        if (taskCustomerId != null) {
            WhCallTaskCustomer customer = taskCustomer != null ? taskCustomer : whCallTaskCustomerMapper.selectById(taskCustomerId);
            if (customer != null) {
                customer.setDialStatus(STATUS_DIALING);
                customer.setCallRecordId(record.getId());
                if (customer.getAssignUserId() == null) {
                    customer.setAssignUserId(userId);
                    customer.setAssignUserName(user.getRealName());
                    customer.setAssignTime(now);
                }
                whCallTaskCustomerMapper.updateById(customer);
            }
        }
        // 坐席状态：发起外呼后进入振铃（未建坐席/离线时静默跳过）
        if (seat != null) {
            whSeatService.systemState(seat.getId(), "RINGING", record.getId(), callTaskId, "发起外呼");
        }

        Map<String, Object> result = new HashMap<>(8);
        result.put("callId", record.getId());
        result.put("callNo", record.getCallNo());
        result.put("displayPhone", displayPhone);
        result.put("calleePhone", calleePhone);
        result.put("status", record.getStatus());
        result.put("recordingPrompt", recordingPromptEnabled() ? "本通话将被录音，用于服务质量与事实核对" : "");
        result.put("platformType", platform.type());
        result.put("platformCallId", dialResult.getPlatformCallId());
        result.put("realCall", platform.configured() && !"MOCK".equals(platform.type()));
        result.put("platformMessage", dialResult.getMessage());
        if (route != null && route.getLine() != null) {
            result.put("lineId", String.valueOf(route.getLine().getId()));
            result.put("lineCode", route.getLine().getLineCode());
            result.put("lineState", route.getState());
            result.put("routeMode", route.getRouteMode());
            result.put("lineMessage", route.getMessage());
        }
        return BaseResult.ofSuccess(result);
    }

    @GetMapping("/platform")
    @ApiOperation("当前外呼线路平台状态（联调/真实线路、配置是否完整）")
    public BaseResult<Map<String, Object>> platform() {
        return BaseResult.ofSuccess(whPlatformFactory.status());
    }

    @PostMapping("/end/{callId}")
    @ApiOperation("结束通话（坐席手动挂断/模拟平台回调）")
    public BaseResult<WhCallRecord> end(@PathVariable Long callId, @RequestBody(required = false) Map<String, Object> body) {
        WhCallRecord record = whCallRecordMapper.selectById(callId);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        SecurityUserInfo user = currentUser();
        if (user == null) {
            return BaseResult.ofFail(4600, "登录状态已失效，请重新登录后再挂断");
        }
        // 归属校验：只能结束本人发起的通话，平台运营可代操作
        if (record.getCallerUserId() != null && user.getUserId() != null
                && !record.getCallerUserId().equals(user.getUserId()) && !whAdminGuard.isPlatformAdmin()) {
            return BaseResult.ofFail(4600, "只能结束本人发起的通话");
        }
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        // 状态由客户端上报，但必须落在合法集合内；durationSec / duration 一律不再采信
        String requestedStatus;
        try {
            requestedStatus = WhCallEndGuard.normalizeRequestedStatus(str(params.get("status")));
        } catch (IllegalArgumentException e) {
            return BaseResult.ofFail(4600, e.getMessage());
        }
        // 重复挂断幂等：已结束的通话直接回放库里的结果，避免反复调用把时长/费用越刷越大
        if (WhCallEndGuard.finished(record.getStatus(), record.getCallEndTime())) {
            return BaseResult.ofSuccess(record);
        }
        Date endTime = new Date();
        String finalStatus = WhCallEndGuard.mergeStatus(record.getStatus(), requestedStatus);
        // 接通时间只取「接通时刻」：优先沿用已记录的接通时间，其次用坐席端上报的接通时间（夹在发起时间与当前时间之间）；
        // 都没有时以服务端首次确认接通的时刻为准。绝不把 call_time 抄成 answer_time，否则振铃时长会被计费。
        Date answerTime = record.getAnswerTime();
        if (answerTime == null && WhCallEndGuard.CONNECTED.equals(finalStatus)) {
            answerTime = WhCallEndGuard.parseAnswerTime(
                    params.get("answerTime") == null ? params.get("answer_time") : params.get("answerTime"),
                    record.getCallTime(), endTime);
            if (answerTime == null) {
                answerTime = endTime;
            }
            record.setAnswerTime(answerTime);
        }
        int serverDuration = WhCallEndGuard.computeDurationSec(record.getCallTime(), answerTime, endTime);
        int existingDuration = record.getDurationSec() == null ? 0 : record.getDurationSec();
        int finalDuration = Math.max(existingDuration, serverDuration);
        record.setDurationSec(finalDuration);
        record.setStatus(finalStatus);
        record.setCallEndTime(endTime);
        String recordingUrl = str(params.get("recordingUrl"));
        if (recordingUrl != null && !recordingUrl.isEmpty()) {
            record.setRecordingUrl(recordingUrl);
        }
        Long billingTenantId = record.getTenantId() != null ? record.getTenantId() : whPlatformResolver.currentTenantId();
        // 只有接通才计费，按最终时长重算/补差
        record.setFee(whBillingService.settle(record, finalStatus, finalDuration, billingTenantId, record.getCallerOrgId()));
        // 录音保存期：优先使用该通电话已设置的档位，未设置时按全局配置
        int retentionMonths = record.getRetentionMonths() == null
                ? Integer.parseInt(configValue("recording.retention.months", "6"))
                : record.getRetentionMonths();
        record.setRecordingExpire(plusMonths(new Date(), retentionMonths));
        whCallRecordMapper.updateById(record);

        // 真实线路：通知平台侧释放通话；联调模式默认直接返回成功
        if (record.getPlatformCallId() != null && record.getPlatformType() != null
                && !"MOCK".equals(record.getPlatformType())) {
            WhCallPlatform platform = whPlatformFactory.current();
            if (platform.type().equals(record.getPlatformType())) {
                platform.hangup(record.getPlatformCallId());
            }
        }

        // 同步任务名单状态：未接通按任务重试策略写入下次可重试时间
        if (record.getCallerUserId() != null) {
            LambdaQueryWrapper<WhCallTaskCustomer> cw = new LambdaQueryWrapper<>();
            cw.eq(WhCallTaskCustomer::getCallRecordId, record.getId()).eq(WhCallTaskCustomer::getDeleteFlag, 0);
            List<WhCallTaskCustomer> customers = whCallTaskCustomerMapper.selectList(cw);
            WhCallTask callTask = record.getTaskId() == null ? null : whCallTaskMapper.selectById(record.getTaskId());
            int retryMax = callTask == null || callTask.getRetryMax() == null ? 0 : callTask.getRetryMax();
            int retryInterval = callTask == null || callTask.getRetryIntervalSec() == null
                    ? 1800 : callTask.getRetryIntervalSec();
            boolean connected = STATUS_CONNECTED.equals(finalStatus);
            Date nextRetry = !connected && retryMax > 0
                    ? new Date(System.currentTimeMillis() + retryInterval * 1000L) : null;
            for (WhCallTaskCustomer c : customers) {
                c.setDialStatus(connected ? "CONNECTED" : "UNREACHED");
                c.setFailCode(connected ? null : ("BUSY".equals(finalStatus) ? "BUSY"
                        : "INVALID".equals(finalStatus) ? "INVALID" : "NO_ANSWER"));
                c.setNextRetryTime(nextRetry);
                whCallTaskCustomerMapper.updateById(c);
            }
            WhSeat seat = whSeatService.findByUserId(record.getCallerUserId());
            if (seat != null) {
                try {
                    whSeatService.systemState(seat.getId(), "ACW", record.getId(), record.getTaskId(), "通话结束");
                } catch (RuntimeException e) {
                    // 挂断本身已成功：坐席状态异常只记录告警，由心跳/扫描任务兜底纠正
                    log.warn("挂断后同步坐席状态失败，seatId={}：{}", seat.getId(), e.getMessage());
                }
            }
        }
        // 手动挂断同样进入后处理流水线（联调/模拟场景没有 CDR 回调）
        try {
            whPostcallService.enqueueForRecord(record, "CALLBACK", null);
        } catch (Exception e) {
            // 入队失败不影响挂断结果，可由补偿扫描兜底
        }
        return BaseResult.ofSuccess(record);
    }

    @GetMapping("/context/{callId}")
    @ApiOperation("通话中同屏上下文（档案信息 + 历史通话）")
    public BaseResult<Map<String, Object>> context(@PathVariable Long callId) {
        WhCallRecord record = whCallRecordMapper.selectById(callId);
        if (record == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        Map<String, Object> result = new HashMap<>(8);
        result.put("call", record);

        // 同档案历史通话（需求 F1：通话中同屏查看该对象档案与历史记录）
        LambdaQueryWrapper<WhCallRecord> history = new LambdaQueryWrapper<>();
        history.eq(WhCallRecord::getDeleteFlag, 0);
        if (record.getTargetId() != null) {
            history.eq(WhCallRecord::getTargetId, record.getTargetId());
        } else {
            history.eq(WhCallRecord::getCalleePhone, record.getCalleePhone());
        }
        history.ne(WhCallRecord::getId, callId).orderByDesc(WhCallRecord::getCallTime).last("limit 10");
        result.put("history", whCallRecordMapper.selectList(history));

        LambdaQueryWrapper<WhTranscript> tw = new LambdaQueryWrapper<>();
        tw.eq(WhTranscript::getCallRecordId, callId).eq(WhTranscript::getDeleteFlag, 0);
        result.put("transcript", whTranscriptMapper.selectOne(tw));
        result.put("recordingPrompt", recordingPromptEnabled() ? "本通话将被录音，用于服务质量与事实核对" : "");
        return BaseResult.ofSuccess(result);
    }

    /**
     * 落库通话记录；极少数情况下毫秒级编号仍可能撞唯一键，重新生成编号后重试。
     * 除编号外的其它失败直接抛出，避免掩盖真实问题。
     */
    private void insertWithCallNoRetry(WhCallRecord record) {
        int attempt = 0;
        while (true) {
            record.setCallNo(whCallNoGenerator.next());
            try {
                whCallRecordMapper.insert(record);
                return;
            } catch (DuplicateKeyException e) {
                attempt++;
                if (attempt >= MAX_CALL_NO_RETRY) {
                    throw new IllegalStateException("通话编号生成冲突，请稍后重试", e);
                }
                // 插入失败时 MyBatis-Plus 已分配主键，重试前清空让数据库重新生成
                record.setId(null);
                record.setCreateTime(null);
                record.setUpdateTime(null);
            }
        }
    }

    private SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
            return null;
        }
    }

    private boolean recordingPromptEnabled() {
        return "true".equalsIgnoreCase(configValue("recording.prompt.enabled", "true"));
    }

    private String configValue(String key, String defaultValue) {
        return whPlatformResolver.config(key, defaultValue);
    }

    private BigDecimal calcFee(int durationSec) {
        // 计费口径：按配置的每分钟单价计费，不足一分钟按一分钟（需求 F2 话费统一结算）
        BigDecimal perMinute;
        try {
            perMinute = new BigDecimal(configValue("call.fee.per.minute", "0.15").trim());
        } catch (NumberFormatException e) {
            perMinute = new BigDecimal("0.15");
        }
        int minutes = durationSec <= 0 ? 0 : (durationSec + 59) / 60;
        return new BigDecimal(minutes).multiply(perMinute);
    }

    private Date plusMonths(Date date, int months) {
        java.util.Calendar calendar = java.util.Calendar.getInstance();
        calendar.setTime(date);
        calendar.add(java.util.Calendar.MONTH, months);
        return calendar.getTime();
    }

    /**
     * 号码标准化并校验：去空格/横线/括号，去 +86 前缀；仅接受手机号、固话（0 开头）与 400/800 号码。
     * 校验不通过返回 null，调用方直接拒绝，不产生通话记录。
     */
    private String normalizePhone(String raw) {
        if (raw == null) {
            return null;
        }
        String p = raw.replaceAll("[\\s\\-()（）]", "");
        if (p.startsWith("+86")) {
            p = p.substring(3);
        } else if (p.startsWith("0086")) {
            p = p.substring(4);
        } else if (p.length() == 13 && p.startsWith("86")) {
            p = p.substring(2);
        }
        if (p.matches("^1[3-9]\\d{9}$")) {
            return p;
        }
        if (p.matches("^0\\d{9,11}$")) {
            return p;
        }
        if (p.matches("^[48]00\\d{7}$")) {
            return p;
        }
        return null;
    }

    private String str(Object value) {
        return value == null ? null : value.toString();
    }

    private Long toLong(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        return Long.parseLong(value.toString());
    }
}
