package com.huake.erp.wh.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huake.erp.wh.dao.mapper.WhLineEventMapper;
import com.huake.erp.wh.dao.mapper.WhLineGroupMapper;
import com.huake.erp.wh.dao.mapper.WhLineHealthMapper;
import com.huake.erp.wh.dao.mapper.WhLineMapper;
import com.huake.erp.wh.dao.mapper.WhLineNumberMapper;
import com.huake.erp.wh.dao.mapper.WhLineProbeMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAccountMapper;
import com.huake.erp.wh.entity.WhLine;
import com.huake.erp.wh.entity.WhLineEvent;
import com.huake.erp.wh.entity.WhLineGroup;
import com.huake.erp.wh.entity.WhLineHealth;
import com.huake.erp.wh.entity.WhLineNumber;
import com.huake.erp.wh.entity.WhLineProbe;
import com.huake.erp.wh.entity.WhPlatformAccount;
import com.huake.erp.wh.platform.WhCallPlatform;
import com.huake.erp.wh.platform.WhPlatformFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * 线路拨测与健康状态机。
 *
 * <p>状态机（纯函数 {@link #evaluate}，便于单测）：</p>
 * <pre>
 * UNKNOWN   --首次成功--> HEALTHY
 * HEALTHY   --连续失败≥3 或 失败率≥50%--> DEGRADED
 * DEGRADED  --连续失败≥5--> OFFLINE
 * OFFLINE   --连续成功≥recoverThreshold--> RECOVERING
 * RECOVERING--稳定≥recoverStableSec--> HEALTHY
 * 任意      --心跳超时2倍--> OFFLINE
 * </pre>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Service
public class WhLineHealthService {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhLineHealthService.class);

    public static final String STATE_UNKNOWN = "UNKNOWN";

    public static final String STATE_HEALTHY = "HEALTHY";

    public static final String STATE_DEGRADED = "DEGRADED";

    public static final String STATE_OFFLINE = "OFFLINE";

    public static final String STATE_RECOVERING = "RECOVERING";

    public static final String RESULT_SUCCESS = "SUCCESS";

    public static final String RESULT_FAIL = "FAIL";

    private static final int DEFAULT_TIMEOUT_MS = 3000;

    private static final int WINDOW_SIZE = 10;

    @Resource
    private WhLineHealthMapper whLineHealthMapper;

    @Resource
    private WhLineProbeMapper whLineProbeMapper;

    @Resource
    private WhLineEventMapper whLineEventMapper;

    @Resource
    private WhLineMapper whLineMapper;

    @Resource
    private WhLineGroupMapper whLineGroupMapper;

    @Resource
    private WhPlatformAccountMapper whPlatformAccountMapper;

    @Resource
    private WhLineNumberMapper whLineNumberMapper;

    @Resource
    private WhLineSettings whLineSettings;

    @Resource
    private WhPlatformFactory whPlatformFactory;

    @Resource
    private WhLineSwitchService whLineSwitchService;

    /**
     * 取线路健康快照，没有则返回 UNKNOWN 的临时对象（不落库）。
     *
     * @param lineId 线路 id
     * @return 健康快照
     */
    public WhLineHealth snapshot(Long lineId) {
        LambdaQueryWrapper<WhLineHealth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineHealth::getLineId, lineId).last("limit 1");
        WhLineHealth health = whLineHealthMapper.selectOne(wrapper);
        if (health != null) {
            return health;
        }
        health = new WhLineHealth();
        health.setLineId(lineId);
        health.setState(STATE_UNKNOWN);
        health.setSuccessCount(0);
        health.setFailCount(0);
        health.setConsecutiveFail(0);
        health.setConsecutiveSuccess(0);
        health.setFailRate(BigDecimal.ZERO);
        health.setConcurrencyUsed(0);
        return health;
    }

    /**
     * 手动/批量拨测。
     *
     * @param lineIds 线路 id
     * @param probeType TCP/HTTP/TEST_CALL
     * @param triggerType MANUAL/SCHEDULE
     * @param operatorId 操作人
     * @param operatorName 操作人姓名
     * @param testPhone 试呼号码
     * @return 每条线路的结果
     */
    public List<Map<String, Object>> probeBatch(List<Long> lineIds, String probeType, String triggerType,
                                                Long operatorId, String operatorName, String testPhone) {
        List<Map<String, Object>> results = new ArrayList<>();
        if (lineIds == null || lineIds.isEmpty()) {
            return results;
        }
        // 去重，避免同一次批量拨测对同一线路并发写健康快照触发唯一键冲突
        List<Long> distinctIds = new ArrayList<>(new java.util.LinkedHashSet<>(lineIds));
        int poolSize = Math.min(8, distinctIds.size());
        ExecutorService executor = Executors.newFixedThreadPool(poolSize);
        try {
            List<Callable<Map<String, Object>>> tasks = new ArrayList<>();
            for (Long lineId : distinctIds) {
                tasks.add(() -> probe(lineId, probeType, triggerType, operatorId, operatorName, testPhone));
            }
            List<Future<Map<String, Object>>> futures = executor.invokeAll(tasks);
            for (Future<Map<String, Object>> future : futures) {
                try {
                    results.add(future.get());
                } catch (Exception e) {
                    LOGGER.warn("线路拨测任务执行失败：{}", e.getMessage());
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            executor.shutdown();
            try {
                executor.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return results;
    }

    /**
     * 单条线路拨测：执行探测 → 落拨测明细 → 更新健康快照 → 状态跨档写事件 → 触发切换判定。
     *
     * @param lineId 线路 id
     * @param probeType 探测类型
     * @param triggerType 触发方式
     * @param operatorId 操作人
     * @param operatorName 操作人姓名
     * @param testPhone 试呼号码
     * @return 拨测结果
     */
    public Map<String, Object> probe(Long lineId, String probeType, String triggerType,
                                     Long operatorId, String operatorName, String testPhone) {
        Map<String, Object> result = new LinkedHashMap<>();
        WhLine line = lineId == null ? null : whLineMapper.selectById(lineId);
        if (line == null) {
            result.put("lineId", lineId == null ? null : String.valueOf(lineId));
            result.put("result", RESULT_FAIL);
            result.put("errorCode", "LINE_NOT_FOUND");
            result.put("errorMsg", "线路不存在");
            return result;
        }
        String type = normalizeProbeType(probeType);
        boolean testCall = "TEST_CALL".equals(type);
        if (testCall && (whLineSettings == null || !whLineSettings.testCallEnabled())) {
            // 开关关闭时直接返回禁用，不落拨测、不改健康
            result.put("lineId", String.valueOf(line.getId()));
            result.put("lineCode", line.getLineCode());
            result.put("probeType", type);
            result.put("result", RESULT_FAIL);
            result.put("errorCode", "TEST_CALL_DISABLED");
            result.put("errorMsg", "试呼拨测未开启（line.probe.testCall.enabled=false）");
            result.put("disabled", true);
            result.put("healthAffected", false);
            return result;
        }
        ProbeOutcome outcome;
        if (testCall) {
            outcome = runTestCall(line, testPhone);
        } else if ("HTTP".equals(type)) {
            outcome = runHttp(line);
        } else {
            outcome = runTcp(line);
        }

        Date now = new Date();
        WhLineProbe probe = new WhLineProbe();
        probe.setLineId(line.getId());
        probe.setProbeNo(probeNo(now));
        probe.setProbeType(type);
        probe.setTriggerType(triggerType == null ? "MANUAL" : triggerType);
        probe.setTarget(outcome.target);
        probe.setResult(outcome.success ? RESULT_SUCCESS : RESULT_FAIL);
        probe.setRttMs(outcome.rttMs);
        probe.setErrorCode(outcome.errorCode);
        probe.setErrorMsg(truncate(outcome.errorMsg, 250));
        probe.setCost(BigDecimal.ZERO);
        probe.setOperatorId(operatorId);
        probe.setOperatorName(operatorName);
        probe.setProbeTime(now);
        probe.setDeleteFlag(0);
        whLineProbeMapper.insert(probe);

        // 试呼只做独立记录，不参与常规 TCP/HTTP 健康状态机
        WhLineHealth health = testCall ? snapshot(line.getId()) : applyProbeResult(line, probe, now);

        result.put("lineId", String.valueOf(line.getId()));
        result.put("lineCode", line.getLineCode());
        result.put("probeId", String.valueOf(probe.getId()));
        result.put("probeNo", probe.getProbeNo());
        result.put("probeType", type);
        result.put("result", probe.getResult());
        result.put("rttMs", probe.getRttMs());
        result.put("errorCode", probe.getErrorCode());
        result.put("errorMsg", probe.getErrorMsg());
        result.put("state", health.getState());
        result.put("failRate", health.getFailRate());
        result.put("testCall", testCall);
        result.put("healthAffected", !testCall);
        return result;
    }

    /**
     * 把一次拨测结果写入健康快照，必要时写状态变更事件。
     *
     * @param line 线路
     * @param probe 拨测记录
     * @param now 当前时间
     * @return 更新后的健康快照
     */
    public WhLineHealth applyProbeResult(WhLine line, WhLineProbe probe, Date now) {
        WhLineHealth health = snapshot(line.getId());
        String fromState = health.getState() == null ? STATE_UNKNOWN : health.getState();
        boolean success = RESULT_SUCCESS.equals(probe.getResult());

        int consecutiveSuccess = success ? nvl(health.getConsecutiveSuccess()) + 1 : 0;
        int consecutiveFail = success ? 0 : nvl(health.getConsecutiveFail()) + 1;
        health.setConsecutiveSuccess(consecutiveSuccess);
        health.setConsecutiveFail(consecutiveFail);

        List<WhLineProbe> recent = recentProbes(line.getId(), WINDOW_SIZE);
        int successCount = 0;
        int failCount = 0;
        int rttSum = 0;
        int rttCount = 0;
        for (WhLineProbe item : recent) {
            if (RESULT_SUCCESS.equals(item.getResult())) {
                successCount++;
                if (item.getRttMs() != null) {
                    rttSum += item.getRttMs();
                    rttCount++;
                }
            } else {
                failCount++;
            }
        }
        BigDecimal failRate = BigDecimal.ZERO;
        if (successCount + failCount > 0) {
            failRate = new BigDecimal(failCount * 100)
                    .divide(new BigDecimal(successCount + failCount), 2, RoundingMode.HALF_UP);
        }
        health.setSuccessCount(successCount);
        health.setFailCount(failCount);
        health.setFailRate(failRate);
        health.setAvgRttMs(rttCount == 0 ? null : rttSum / rttCount);
        health.setLastProbeTime(now);
        if (success) {
            health.setLastSuccessTime(now);
            health.setLastErrorCode(null);
            health.setLastErrorMsg(null);
        } else {
            health.setLastFailTime(now);
            health.setLastErrorCode(probe.getErrorCode());
            health.setLastErrorMsg(truncate(probe.getErrorMsg(), 250));
        }

        WhLineGroup group = line.getGroupId() == null ? null : whLineGroupMapper.selectById(line.getGroupId());
        String toState = evaluate(fromState, consecutiveFail, consecutiveSuccess, failRate,
                health.getLastFailTime(), now,
                group == null ? 300 : intValue(group.getRecoverStableSec(), 300),
                group == null ? 3 : intValue(group.getRecoverThreshold(), 3));
        health.setState(toState);
        if (!toState.equals(fromState)) {
            health.setStateChangeTime(now);
            health.setUpdateTime(now);
            if (health.getId() == null) {
                health.setId(null);
                whLineHealthMapper.insert(health);
            } else {
                whLineHealthMapper.updateById(health);
            }
            writeStateEvent(line, fromState, toState, probe.getErrorMsg());
        } else {
            health.setUpdateTime(now);
            if (health.getId() == null) {
                whLineHealthMapper.insert(health);
            } else {
                whLineHealthMapper.updateById(health);
            }
        }

        // 状态变化或仍处于不可用状态时，触发主备组自动切换判定
        if (group != null && !STATE_HEALTHY.equals(toState)) {
            try {
                whLineSwitchService.evaluateGroup(group, "SYSTEM");
            } catch (Exception e) {
                LOGGER.warn("线路 {} 拨测后自动切换判定失败：{}", line.getLineCode(), e.getMessage());
            }
        }
        return health;
    }

    /**
     * 心跳超时检查：超过 2 倍巡检间隔没有拨测结果的线路置为 OFFLINE。
     *
     * @param intervalSec 巡检间隔（秒）
     * @return 置为离线的线路数
     */
    public int checkHeartbeatTimeout(int intervalSec) {
        Date now = new Date();
        long deadline = now.getTime() - Math.max(60, intervalSec) * 2L * 1000L;
        List<WhLineHealth> list = whLineHealthMapper.selectList(new LambdaQueryWrapper<>());
        int changed = 0;
        for (WhLineHealth health : list) {
            if (health.getLastProbeTime() == null || STATE_OFFLINE.equals(health.getState())) {
                continue;
            }
            if (health.getLastProbeTime().getTime() > deadline) {
                continue;
            }
            WhLine line = whLineMapper.selectById(health.getLineId());
            if (line == null) {
                continue;
            }
            String from = health.getState();
            health.setState(STATE_OFFLINE);
            health.setLastErrorCode("HEARTBEAT_TIMEOUT");
            health.setLastErrorMsg("超过 " + (Math.max(60, intervalSec) * 2) + " 秒未收到拨测结果");
            health.setStateChangeTime(now);
            health.setUpdateTime(now);
            whLineHealthMapper.updateById(health);
            writeStateEvent(line, from, STATE_OFFLINE, "心跳超时");
            changed++;
            if (line.getGroupId() != null) {
                WhLineGroup group = whLineGroupMapper.selectById(line.getGroupId());
                if (group != null) {
                    try {
                        whLineSwitchService.evaluateGroup(group, "SYSTEM");
                    } catch (Exception e) {
                        LOGGER.warn("心跳超时后自动切换判定失败：{}", e.getMessage());
                    }
                }
            }
        }
        return changed;
    }

    /**
     * 健康状态机（纯函数）。
     *
     * @param current 当前状态
     * @param consecutiveFail 连续失败次数
     * @param consecutiveSuccess 连续成功次数
     * @param failRate 窗口失败率（0-100）
     * @param lastFailTime 最近失败时间
     * @param now 当前时间
     * @param recoverStableSec 回切稳定时长（秒）
     * @param recoverThreshold 恢复所需连续成功次数
     * @return 目标状态
     */
    public static String evaluate(String current, int consecutiveFail, int consecutiveSuccess,
                                  BigDecimal failRate, Date lastFailTime, Date now,
                                  int recoverStableSec, int recoverThreshold) {
        String state = current == null ? STATE_UNKNOWN : current;
        int recoverNeed = Math.max(1, recoverThreshold);
        if (consecutiveSuccess > 0) {
            if (STATE_OFFLINE.equals(state)) {
                return consecutiveSuccess >= recoverNeed ? STATE_RECOVERING : STATE_OFFLINE;
            }
            if (STATE_RECOVERING.equals(state)) {
                boolean stable = lastFailTime == null
                        || now.getTime() - lastFailTime.getTime() >= Math.max(0, recoverStableSec) * 1000L;
                return consecutiveSuccess >= recoverNeed && stable ? STATE_HEALTHY : STATE_RECOVERING;
            }
            if (STATE_DEGRADED.equals(state)) {
                return consecutiveSuccess >= recoverNeed ? STATE_HEALTHY : STATE_DEGRADED;
            }
            return STATE_HEALTHY;
        }
        if (consecutiveFail >= 5) {
            return STATE_OFFLINE;
        }
        if (consecutiveFail >= 3) {
            return STATE_DEGRADED;
        }
        if (failRate != null && failRate.compareTo(new BigDecimal("50")) >= 0) {
            return STATE_DEGRADED;
        }
        return state;
    }

    /**
     * 最近若干条拨测记录。
     *
     * @param lineId 线路 id
     * @param limit 条数
     * @return 拨测记录
     */
    public List<WhLineProbe> recentProbes(Long lineId, int limit) {
        LambdaQueryWrapper<WhLineProbe> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineProbe::getLineId, lineId)
                // 试呼是独立验证手段，不参与常规健康窗口
                .ne(WhLineProbe::getProbeType, "TEST_CALL")
                .orderByDesc(WhLineProbe::getProbeTime)
                .orderByDesc(WhLineProbe::getId)
                .last("limit " + Math.max(1, limit));
        return whLineProbeMapper.selectList(wrapper);
    }

    /**
     * 写状态变更事件；同一线路同一目标状态在 5 秒内去重，避免连续 FAIL 重复写。
     */
    private void writeStateEvent(WhLine line, String fromState, String toState, String reason) {
        LambdaQueryWrapper<WhLineEvent> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineEvent::getLineId, line.getId())
                .eq(WhLineEvent::getEventType, "STATE_CHANGE")
                .eq(WhLineEvent::getToState, toState)
                .ge(WhLineEvent::getEventTime, new Date(System.currentTimeMillis() - 5000))
                .last("limit 1");
        if (whLineEventMapper.selectOne(wrapper) != null) {
            return;
        }
        WhLineEvent event = new WhLineEvent();
        event.setLineId(line.getId());
        event.setGroupId(line.getGroupId());
        event.setEventType("STATE_CHANGE");
        event.setFromState(fromState);
        event.setToState(toState);
        event.setReason(truncate(reason, 250));
        event.setSource("SYSTEM");
        event.setEventTime(new Date());
        event.setTenantId(line.getTenantId() == null ? 0L : line.getTenantId());
        event.setDeleteFlag(0);
        whLineEventMapper.insert(event);
    }

    private ProbeOutcome runTcp(WhLine line) {
        Target target = resolveTarget(line);
        if (target.host == null) {
            return ProbeOutcome.fail("NO_TARGET", "线路未配置探测地址（protocol_json.host 或账号 endpoint）", null);
        }
        ProbeOutcome outcome = new ProbeOutcome();
        outcome.target = target.host + ":" + target.port;
        long start = System.currentTimeMillis();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(target.host, target.port), DEFAULT_TIMEOUT_MS);
            outcome.success = true;
        } catch (SocketTimeoutException e) {
            outcome.errorCode = "TIMEOUT";
            outcome.errorMsg = "TCP 连接超时（" + DEFAULT_TIMEOUT_MS + "ms）";
        } catch (UnknownHostException e) {
            outcome.errorCode = "UNKNOWN_HOST";
            outcome.errorMsg = "无法解析主机：" + target.host;
        } catch (ConnectException e) {
            outcome.errorCode = "CONNECT_REFUSED";
            outcome.errorMsg = "连接被拒绝：" + target.host + ":" + target.port;
        } catch (IOException e) {
            outcome.errorCode = "IO_ERROR";
            outcome.errorMsg = e.getMessage();
        } catch (Exception e) {
            outcome.errorCode = "ERROR";
            outcome.errorMsg = e.getMessage();
        }
        outcome.rttMs = (int) (System.currentTimeMillis() - start);
        return outcome;
    }

    private ProbeOutcome runHttp(WhLine line) {
        Target target = resolveTarget(line);
        String url = target.url;
        if (url == null) {
            return ProbeOutcome.fail("NO_TARGET", "线路未配置 HTTP 探测地址", null);
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "http://" + url;
        }
        ProbeOutcome outcome = new ProbeOutcome();
        outcome.target = truncate(url, 120);
        long start = System.currentTimeMillis();
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(DEFAULT_TIMEOUT_MS);
            connection.setReadTimeout(DEFAULT_TIMEOUT_MS);
            connection.setRequestMethod("GET");
            connection.setInstanceFollowRedirects(true);
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                outcome.errorCode = "HTTP_" + code;
                outcome.errorMsg = "HTTP 状态异常：" + code;
            } else {
                String body = new String(connection.getInputStream().readNBytes(65536), StandardCharsets.UTF_8);
                BizCheck biz = checkBusinessCode(body);
                if (biz.success) {
                    outcome.success = true;
                } else {
                    outcome.errorCode = biz.code;
                    outcome.errorMsg = biz.message;
                }
            }
        } catch (SocketTimeoutException e) {
            outcome.errorCode = "TIMEOUT";
            outcome.errorMsg = "HTTP 探测超时（" + DEFAULT_TIMEOUT_MS + "ms）";
        } catch (UnknownHostException e) {
            outcome.errorCode = "UNKNOWN_HOST";
            outcome.errorMsg = "无法解析主机";
        } catch (Exception e) {
            outcome.errorCode = "HTTP_ERROR";
            outcome.errorMsg = e.getMessage();
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
        outcome.rttMs = (int) (System.currentTimeMillis() - start);
        return outcome;
    }

    /**
     * 业务码判定：HTTP 200 只代表网关可达，仍需校验响应 JSON 的业务码。
     *
     * <p>兼容 code/bizCode/retCode/returnCode/errorCode/errCode/resultCode，
     * 0/200/SUCCESS/OK 视为成功；40001 等异常码直接判失败。</p>
     */
    private BizCheck checkBusinessCode(String body) {
        if (body == null || body.trim().isEmpty()) {
            return BizCheck.ok();
        }
        JSONObject json;
        try {
            json = JSON.parseObject(body);
        } catch (Exception e) {
            // 非 JSON（如健康检查页）按 HTTP 可达处理
            return BizCheck.ok();
        }
        if (json == null) {
            return BizCheck.ok();
        }
        if (json.containsKey("success")) {
            Object success = json.get("success");
            if (success instanceof Boolean && !((Boolean) success)) {
                return BizCheck.fail("BIZ_FAIL", "业务返回 success=false");
            }
            if (success != null && !(success instanceof Boolean)
                    && !isSuccessCode(String.valueOf(success))) {
                return BizCheck.fail("BIZ_FAIL", "业务返回 success=" + success);
            }
        }
        String[] keys = {"code", "bizCode", "retCode", "returnCode", "errorCode", "errCode", "resultCode"};
        for (String key : keys) {
            if (!json.containsKey(key)) {
                continue;
            }
            Object value = json.get(key);
            if (value == null) {
                continue;
            }
            String text = String.valueOf(value).trim();
            if (isSuccessCode(text)) {
                return BizCheck.ok();
            }
            String message = firstText(json.getString("msg"), json.getString("message"));
            return BizCheck.fail("BIZ_" + text,
                    "业务码异常：" + text + (message == null ? "" : "（" + message + "）"));
        }
        return BizCheck.ok();
    }

    private boolean isSuccessCode(String value) {
        if (value == null) {
            return true;
        }
        String text = value.trim();
        return "0".equals(text) || "200".equals(text)
                || "SUCCESS".equalsIgnoreCase(text) || "OK".equalsIgnoreCase(text)
                || "TRUE".equalsIgnoreCase(text);
    }

    /**
     * 业务码判定结果。
     */
    private static class BizCheck {
        private boolean success;
        private String code;
        private String message;

        private static BizCheck ok() {
            BizCheck result = new BizCheck();
            result.success = true;
            return result;
        }

        private static BizCheck fail(String code, String message) {
            BizCheck result = new BizCheck();
            result.success = false;
            result.code = code;
            result.message = message;
            return result;
        }
    }

    private ProbeOutcome runTestCall(WhLine line, String testPhone) {
        if (testPhone == null || testPhone.trim().isEmpty()) {
            return ProbeOutcome.fail("TEST_CALL_NO_PHONE", "试呼拨测需要提供测试号码", null);
        }
        String callerPhone = defaultNumber(line.getId());
        if (callerPhone == null || callerPhone.trim().isEmpty()) {
            return ProbeOutcome.fail("TEST_CALL_NO_CALLER",
                    "线路未配置默认外显号码，无法发起试呼", testPhone);
        }
        WhCallPlatform platform = whPlatformFactory == null ? null : whPlatformFactory.current();
        if (platform == null || !platform.configured()) {
            return ProbeOutcome.fail("TEST_CALL_NOT_CONFIGURED",
                    "当前线路平台未配置，无法发起真实试呼", testPhone);
        }
        long start = System.currentTimeMillis();
        try {
            WhCallPlatform.DialRequest request = new WhCallPlatform.DialRequest();
            request.setCallNo("TC" + new SimpleDateFormat("yyyyMMddHHmmssSSS").format(new Date()));
            request.setCallerPhone(callerPhone.trim());
            request.setCalleePhone(testPhone.trim());
            request.setRecordingPrompt("线路拨测试呼");
            WhCallPlatform.DialResult dialResult = platform.dial(request);
            ProbeOutcome outcome = new ProbeOutcome();
            outcome.target = testPhone.trim();
            outcome.rttMs = (int) (System.currentTimeMillis() - start);
            if (dialResult != null && dialResult.isAccepted()) {
                outcome.success = true;
            } else {
                outcome.errorCode = "TEST_CALL_REJECTED";
                outcome.errorMsg = dialResult == null || dialResult.getMessage() == null
                        ? "试呼被平台拒绝" : dialResult.getMessage();
            }
            return outcome;
        } catch (Exception e) {
            ProbeOutcome outcome = ProbeOutcome.fail("TEST_CALL_ERROR",
                    "试呼异常：" + e.getMessage(), testPhone.trim());
            outcome.rttMs = (int) (System.currentTimeMillis() - start);
            return outcome;
        }
    }

    private String defaultNumber(Long lineId) {
        LambdaQueryWrapper<WhLineNumber> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineNumber::getLineId, lineId)
                .eq(WhLineNumber::getStatus, 1)
                .eq(WhLineNumber::getDeleteFlag, 0)
                .orderByDesc(WhLineNumber::getIsDefault)
                .orderByAsc(WhLineNumber::getId)
                .last("limit 1");
        WhLineNumber number = whLineNumberMapper.selectOne(wrapper);
        return number == null ? null : number.getPhoneNo();
    }

    private Target resolveTarget(WhLine line) {
        Target target = new Target();
        JSONObject protocol = parseJson(line.getProtocolJson());
        if (protocol != null) {
            target.host = firstText(protocol.getString("host"), protocol.getString("probeHost"));
            Integer port = protocol.getInteger("port");
            if (port == null) {
                port = protocol.getInteger("probePort");
            }
            target.port = port;
            target.url = firstText(protocol.getString("healthUrl"), protocol.getString("endpoint"));
            if (target.url == null) {
                target.url = protocol.getString("url");
            }
            Integer timeout = protocol.getInteger("timeoutMs");
            if (timeout != null && timeout > 0) {
                // 单线路超时暂固定 3s，避免过短误判；保留字段供后续使用
                target.timeoutMs = timeout;
            }
        }
        WhPlatformAccount account = line.getAccountId() == null ? null
                : whPlatformAccountMapper.selectById(line.getAccountId());
        if (target.url == null && account != null) {
            target.url = account.getEndpoint();
        }
        if (target.host == null && target.url != null) {
            parseHostPort(target);
        }
        if (target.host == null && account != null && account.getEndpoint() != null) {
            target.url = target.url == null ? account.getEndpoint() : target.url;
            parseHostPort(target);
        }
        if (target.port == null) {
            target.port = target.url != null && target.url.startsWith("https://") ? 443 : 80;
        }
        return target;
    }

    private void parseHostPort(Target target) {
        try {
            String raw = target.url.trim();
            if (!raw.startsWith("http://") && !raw.startsWith("https://")) {
                if (raw.contains(":") && !raw.contains("/")) {
                    String[] parts = raw.split(":");
                    target.host = parts[0];
                    target.port = Integer.parseInt(parts[1]);
                    return;
                }
                raw = "http://" + raw;
            }
            URI uri = URI.create(raw);
            target.host = uri.getHost();
            if (uri.getPort() > 0) {
                target.port = uri.getPort();
            }
        } catch (Exception e) {
            LOGGER.debug("解析探测地址失败：{}", target.url);
        }
    }

    private JSONObject parseJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            return JSON.parseObject(json);
        } catch (Exception e) {
            return null;
        }
    }

    private String normalizeProbeType(String type) {
        if (type == null) {
            return "TCP";
        }
        String upper = type.trim().toUpperCase();
        if ("HTTP".equals(upper) || "TEST_CALL".equals(upper)) {
            return upper;
        }
        return "TCP";
    }

    private String probeNo(Date now) {
        return "LP" + new SimpleDateFormat("yyyyMMddHHmmssSSS").format(now)
                + String.format("%03d", (int) (Math.random() * 1000));
    }

    private int nvl(Integer value) {
        return value == null ? 0 : value;
    }

    private int intValue(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    private String firstText(String first, String second) {
        if (first != null && !first.trim().isEmpty()) {
            return first.trim();
        }
        if (second != null && !second.trim().isEmpty()) {
            return second.trim();
        }
        return null;
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    /**
     * 探测目标。
     */
    private static class Target {
        private String host;
        private Integer port;
        private String url;
        private Integer timeoutMs;
    }

    /**
     * 单次探测结果。
     */
    private static class ProbeOutcome {
        private boolean success;
        private Integer rttMs;
        private String errorCode;
        private String errorMsg;
        private String target;

        private static ProbeOutcome fail(String code, String message, String target) {
            ProbeOutcome outcome = new ProbeOutcome();
            outcome.errorCode = code;
            outcome.errorMsg = message;
            outcome.target = target;
            return outcome;
        }
    }
}
