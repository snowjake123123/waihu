package com.huake.erp.wh.platform;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 通用 HTTP 线路网关适配。
 *
 * <p>把外呼请求以 JSON POST 到企业自研或第三方线路网关，适用于容联云、天润融通、
 * 合力亿捷等无法直接用 SDK 对接、但可以包一层网关的线路商。</p>
 *
 * <p>请求报文：</p>
 * <pre>
 * POST {platform.generic.url}
 * Authorization: Bearer {platform.generic.token}（可空）
 * {
 *   "callNo": "WH2026...",
 *   "recordId": 123,
 *   "callerPhone": "坐席外显手机号",
 *   "calleePhone": "被叫号码",
 *   "recordingPrompt": "本通话将被录音..."
 * }
 * </pre>
 *
 * <p>期望响应：{@code {"success": true, "callId": "平台通话ID", "message": "已受理"}}。
 * 网关侧完成真实拨号后，把通话结果 POST 回 {@code /wh/call/cdr-callback} 即可闭环。</p>
 *
 * @author mcf
 * @since 2026-11-15
 */
@Component
public class GenericHttpCallPlatform extends AbstractHttpCallPlatform {

    @Override
    public String type() {
        return "GENERIC_HTTP";
    }

    @Override
    public boolean configured() {
        return !config("platform.generic.url", "").isEmpty();
    }

    @Override
    public String describe() {
        if (configured()) {
            return "通用 HTTP 线路网关：" + config("platform.generic.url", "");
        }
        return "通用 HTTP 线路网关：未配置 platform.generic.url";
    }

    @Override
    public DialResult dial(DialRequest request) {
        if (!configured()) {
            return DialResult.fail("未配置线路网关地址 platform.generic.url，无法发起真实外呼");
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("callNo", request.getCallNo());
            payload.put("recordId", request.getRecordId());
            payload.put("callerPhone", request.getCallerPhone());
            payload.put("calleePhone", request.getCalleePhone());
            payload.put("recordingPrompt", request.getRecordingPrompt());
            int timeout = Integer.parseInt(config("platform.generic.timeoutMs", "15000"));
            String body = httpPostJson(config("platform.generic.url", ""), toJson(payload),
                    config("platform.generic.token", ""), timeout);
            JsonNode json = parseJson(body);
            if (json == null) {
                return DialResult.fail("线路网关返回无法解析：" + body);
            }
            boolean success = json.path("success").asBoolean(false)
                    || "OK".equalsIgnoreCase(json.path("code").asText(""))
                    || "200".equals(json.path("code").asText(""));
            if (!success) {
                return DialResult.fail("线路网关拒绝外呼：" + json.path("message").asText(body));
            }
            String callId = json.path("callId").asText("");
            if (callId.isEmpty()) {
                callId = json.path("data").path("callId").asText("");
            }
            DialResult result = DialResult.ok(callId, "线路网关已受理外呼");
            result.getRaw().put("response", body);
            return result;
        } catch (Exception e) {
            return DialResult.fail("调用线路网关失败：" + e.getMessage());
        }
    }
}
