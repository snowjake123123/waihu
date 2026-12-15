package com.huake.erp.wh.platform;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Base64;
import java.util.Date;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.UUID;

/**
 * 阿里云云呼叫中心（CCC）坐席外呼适配。
 *
 * <p>调用 RPC 风格接口 {@code MakeCall}（Version 2020-07-01，Endpoint ccc.cn-shanghai.aliyuncs.com），
 * 使用 HMAC-SHA1 签名。需要在「系统配置」中补齐：</p>
 * <ul>
 *     <li>platform.accessKeyId / platform.accessKeySecret —— 阿里云访问密钥；</li>
 *     <li>platform.ali.instanceId —— 呼叫中心实例 ID；</li>
 *     <li>platform.ali.userId —— 坐席在呼叫中心内的用户 ID；</li>
 *     <li>platform.ali.skillGroupId —— 技能组 ID；</li>
 *     <li>platform.ali.caller —— 外显号码（须为实例下已申请的号码，可空，由实例默认外显）；</li>
 *     <li>platform.regionId —— 地域，默认 cn-shanghai。</li>
 * </ul>
 *
 * <p>通话结果由呼叫中心通过 CDR 回调 {@code /wh/call/cdr-callback} 回写，
 * 回调报文可携带 callNo 或 platformCallId 匹配通话记录。</p>
 *
 * @author mcf
 * @since 2026-11-15
 */
@Component
public class AliCccCallPlatform extends AbstractHttpCallPlatform {

    private static final String API_VERSION = "2020-07-01";

    @Override
    public String type() {
        return "ALI_CCC";
    }

    @Override
    public boolean configured() {
        return !config("platform.accessKeyId", "").isEmpty()
                && !config("platform.accessKeySecret", "").isEmpty()
                && !config("platform.ali.instanceId", "").isEmpty()
                && !config("platform.ali.userId", "").isEmpty();
    }

    @Override
    public String describe() {
        if (configured()) {
            return "阿里云云呼叫中心坐席外呼（MakeCall）：真实线路，通话结果由 CDR 回调回写";
        }
        return "阿里云云呼叫中心：缺少 AccessKey / 实例 ID / 坐席 ID，暂不能真实拨号";
    }

    @Override
    public DialResult dial(DialRequest request) {
        if (!configured()) {
            return DialResult.fail("阿里云呼叫中心配置不完整（AccessKey/实例/坐席），请在系统配置中补齐后再发起外呼");
        }
        try {
            TreeMap<String, String> params = new TreeMap<>();
            params.put("Action", "MakeCall");
            params.put("Version", API_VERSION);
            params.put("Format", "JSON");
            params.put("AccessKeyId", config("platform.accessKeyId", ""));
            params.put("SignatureMethod", "HMAC-SHA1");
            params.put("SignatureVersion", "1.0");
            params.put("SignatureNonce", UUID.randomUUID().toString());
            params.put("Timestamp", timestamp());
            params.put("InstanceId", config("platform.ali.instanceId", ""));
            params.put("UserId", config("platform.ali.userId", ""));
            params.put("PhoneNumber", request.getCalleePhone());
            String skillGroupId = config("platform.ali.skillGroupId", "");
            if (!skillGroupId.isEmpty()) {
                params.put("SkillGroupId", skillGroupId);
            }
            String caller = config("platform.ali.caller", "");
            if (!caller.isEmpty()) {
                params.put("Caller", caller);
            }
            String regionId = config("platform.regionId", "cn-shanghai");
            String signature = sign(params, config("platform.accessKeySecret", ""));
            params.put("Signature", signature);

            StringBuilder query = new StringBuilder();
            for (String key : params.keySet()) {
                if (query.length() > 0) {
                    query.append('&');
                }
                query.append(percentEncode(key)).append('=').append(percentEncode(params.get(key)));
            }
            String endpoint = "https://ccc." + regionId + ".aliyuncs.com/?" + query;
            int timeout = Integer.parseInt(config("platform.timeoutMs", "15000"));
            String body = httpGet(endpoint, timeout);

            JsonNode json = parseJson(body);
            if (json == null) {
                return DialResult.fail("呼叫中心返回无法解析：" + body);
            }
            String code = json.path("Code").asText("");
            if (!"OK".equalsIgnoreCase(code)) {
                return DialResult.fail("呼叫中心拒绝外呼：" + code + " " + json.path("Message").asText(""));
            }
            String callId = json.path("Data").path("CallId").asText("");
            if (callId.isEmpty()) {
                callId = json.path("CallId").asText("");
            }
            DialResult result = DialResult.ok(callId, "阿里云呼叫中心已受理外呼");
            result.getRaw().put("requestId", json.path("RequestId").asText(""));
            return result;
        } catch (Exception e) {
            return DialResult.fail("调用阿里云呼叫中心失败：" + e.getMessage());
        }
    }

    /**
     * 计算阿里云 RPC 接口签名。
     *
     * @param params 已排序的参数（不含 Signature）
     * @param accessKeySecret 访问密钥
     * @return Base64 签名串
     * @throws Exception 加密异常
     */
    public String sign(TreeMap<String, String> params, String accessKeySecret) throws Exception {
        StringBuilder canonicalized = new StringBuilder();
        for (String key : params.keySet()) {
            if (canonicalized.length() > 0) {
                canonicalized.append('&');
            }
            canonicalized.append(percentEncode(key)).append('=').append(percentEncode(params.get(key)));
        }
        String stringToSign = "GET&%2F&" + percentEncode(canonicalized.toString());
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec((accessKeySecret + "&").getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
        byte[] signData = mac.doFinal(stringToSign.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signData);
    }

    private String percentEncode(String value) throws Exception {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.name())
                .replace("+", "%20")
                .replace("*", "%2A")
                .replace("%7E", "~");
    }

    private String timestamp() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date());
    }
}
