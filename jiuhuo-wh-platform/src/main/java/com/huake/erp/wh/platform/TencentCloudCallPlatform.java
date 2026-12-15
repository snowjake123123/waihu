package com.huake.erp.wh.platform;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TimeZone;

/**
 * 腾讯云联络中心（TCCC）坐席外呼适配。
 *
 * <p>按腾讯云 API 3.0 规范使用 TC3-HMAC-SHA256 签名，向
 * {@code https://{endpoint}/} 发起 JSON POST 请求。默认走云联络中心双呼接口
 * {@code CreateCallOutSession}（先呼座席手机、接听后转呼客户）。需在「系统配置」补齐：</p>
 * <ul>
 *     <li>platform.tencent.secretId / platform.tencent.secretKey —— 腾讯云 API 密钥；</li>
 *     <li>platform.tencent.sdkAppId —— 联络中心应用 SdkAppId；</li>
 *     <li>platform.tencent.staffId —— 座席账号（座席邮箱，须已在控制台绑定手机并申请外呼白名单）；</li>
 *     <li>platform.tencent.staffMobile —— 座席手机号，仅用于生成白名单提示文案（可选）；</li>
 *     <li>platform.tencent.forceUseMobile —— 是否强制手机外呼，默认 true；实测该接口仅支持手机外呼，须保持 true，false 仅用于诊断；</li>
 *     <li>platform.tencent.caller —— 外显号码（须为应用下已绑定的号码），提交时会统一补 0086 前缀；</li>
 *     <li>platform.tencent.region —— 地域，默认 ap-guangzhou；</li>
 *     <li>platform.tencent.endpoint —— 接口域名，默认 ccc.tencentcloudapi.com；</li>
 *     <li>platform.tencent.version / platform.tencent.action —— 接口版本与动作，便于随账号开通版本调整。</li>
 * </ul>
 *
 * <p>通话结果由腾讯云侧回调 {@code /wh/call/cdr-callback} 回写，报文携带 callNo 或 platformCallId
 * 即可匹配通话记录。</p>
 *
 * @author mcf
 * @since 2026-11-17
 */
@Component
public class TencentCloudCallPlatform extends AbstractHttpCallPlatform {

    private static final String SERVICE = "ccc";

    private static final String ALGORITHM = "TC3-HMAC-SHA256";

    private static final String CONTENT_TYPE = "application/json";

    @Override
    public String type() {
        return "TENCENT_TCCC";
    }

    @Override
    public boolean configured() {
        return !config("platform.tencent.secretId", "").isEmpty()
                && !config("platform.tencent.secretKey", "").isEmpty()
                && !config("platform.tencent.sdkAppId", "").isEmpty();
    }

    @Override
    public String describe() {
        if (configured()) {
            return "腾讯云联络中心（TCCC）坐席外呼：真实线路，通话结果由平台回调回写";
        }
        return "腾讯云联络中心：缺少 SecretId / SecretKey / SdkAppId，暂不能真实拨号";
    }

    @Override
    public DialResult dial(DialRequest request) {
        if (!configured()) {
            return DialResult.fail("腾讯云联络中心配置不完整（SecretId/SecretKey/SdkAppId），请先在系统配置中补齐");
        }
        String caller = config("platform.tencent.caller", "");
        if (caller.isEmpty()) {
            caller = request.getCallerPhone();
        }
        if (caller == null || caller.isEmpty()) {
            return DialResult.fail("腾讯云呼叫中心需要外显号码，请在系统配置或坐席授权中补充后再发起外呼");
        }
        String staffAccount = config("platform.tencent.staffId", "");
        if (staffAccount.isEmpty()) {
            return DialResult.fail("腾讯云呼叫中心双呼需要座席账号（座席邮箱），请在系统配置中补充 platform.tencent.staffId");
        }
        try {
            String host = config("platform.tencent.endpoint", "ccc.tencentcloudapi.com");
            String region = config("platform.tencent.region", "ap-guangzhou");
            String version = config("platform.tencent.version", "2020-02-10");
            String action = config("platform.tencent.action", "CreateCallOutSession");
            String secretId = config("platform.tencent.secretId", "");
            String secretKey = config("platform.tencent.secretKey", "");

            Map<String, Object> payload = new LinkedHashMap<>();
            String sdkAppId = config("platform.tencent.sdkAppId", "");
            try {
                payload.put("SdkAppId", Long.parseLong(sdkAppId));
            } catch (NumberFormatException e) {
                payload.put("SdkAppId", sdkAppId);
            }
            // 腾讯云要求国内号码带 0086 前缀，统一格式化后再提交
            String callee = toTencentNumber(request.getCalleePhone());
            String callerNumber = toTencentNumber(caller);
            payload.put("UserId", staffAccount);
            payload.put("Callee", callee);
            payload.put("Callers", java.util.Collections.singletonList(callerNumber));
            payload.put("IsForceUseMobile", forceUseMobile());
            payload.put("UUI", request.getCallNo());
            String body = toJson(payload);

            long timestamp = System.currentTimeMillis() / 1000L;
            String date = utcDate(timestamp);
            String hashedPayload = sha256Hex(body);
            String canonicalRequest = "POST\n/\n\ncontent-type:" + CONTENT_TYPE + "\nhost:" + host + "\n\n"
                    + "content-type;host\n" + hashedPayload;
            String stringToSign = ALGORITHM + "\n" + timestamp + "\n" + date + "/" + SERVICE + "/tc3_request\n"
                    + sha256Hex(canonicalRequest);
            byte[] secretDate = hmacSha256(("TC3" + secretKey).getBytes(StandardCharsets.UTF_8), date);
            byte[] secretService = hmacSha256(secretDate, SERVICE);
            byte[] secretSigning = hmacSha256(secretService, "tc3_request");
            String signature = toHex(hmacSha256(secretSigning, stringToSign));

            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("Content-Type", CONTENT_TYPE);
            headers.put("Host", host);
            headers.put("X-TC-Action", action);
            headers.put("X-TC-Version", version);
            headers.put("X-TC-Timestamp", String.valueOf(timestamp));
            headers.put("X-TC-Region", region);
            headers.put("Authorization", ALGORITHM + " Credential=" + secretId + "/" + date + "/" + SERVICE
                    + "/tc3_request, SignedHeaders=content-type;host, Signature=" + signature);

            int timeout = Integer.parseInt(config("platform.timeoutMs", "15000"));
            String responseBody = httpPostJson("https://" + host + "/", body, headers, timeout);
            JsonNode json = parseJson(responseBody);
            if (json == null) {
                return DialResult.fail("腾讯云联络中心返回无法解析：" + responseBody);
            }
            JsonNode response = json.path("Response");
            JsonNode error = response.path("Error");
            if (!error.isMissingNode() && !error.isNull()) {
                String code = error.path("Code").asText("");
                if (!code.isEmpty()) {
                    String staffMobile = config("platform.tencent.staffMobile", "");
                    if (staffMobile.isEmpty() && caller != null && caller.matches("1[3-9]\\d{9}|\\+?86\\d{11}|0086\\d{11}")) {
                        staffMobile = caller;
                    }
                    return DialResult.fail(friendlyError(code, error.path("Message").asText(""),
                            callee, callerNumber, staffMobile));
                }
            }
            String callId = response.path("SessionId").asText("");
            if (callId.isEmpty()) {
                callId = response.path("CallId").asText("");
            }
            if (callId.isEmpty()) {
                callId = response.path("Data").path("CallId").asText("");
            }
            DialResult result = DialResult.ok(callId, "腾讯云联络中心已受理外呼");
            result.getRaw().put("requestId", response.path("RequestId").asText(""));
            result.getRaw().put("callee", callee);
            result.getRaw().put("caller", callerNumber);
            return result;
        } catch (Exception e) {
            return DialResult.fail("调用腾讯云联络中心失败：" + e.getMessage());
        }
    }

    /**
     * 把号码归一成腾讯云要求的形式：0086 + 国内号码（去国际前缀、去前导 0）。
     *
     * <p>腾讯云 CreateCallOutSession 对 Callee / Callers 校验号码格式，不带 0086 会返回
     * {@code InvalidParameterValue Callee前缀需要加上0086}。</p>
     *
     * @param raw 原始号码，可能带 +86、86、0086、空格、连字符
     * @return 0086 开头的号码；入参为空时返回空串
     */
    private String toTencentNumber(String raw) {
        if (raw == null) {
            return "";
        }
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) {
            return "";
        }
        if (digits.startsWith("0086")) {
            return digits;
        }
        if (digits.startsWith("86") && digits.length() > 11) {
            digits = digits.substring(2);
        }
        // 国内固话带区号前导 0（如 02988888888），腾讯云要求去掉前导 0
        if (digits.startsWith("0")) {
            digits = digits.replaceFirst("^0+", "");
        }
        return "0086" + digits;
    }

    /**
     * 是否强制手机外呼。手机外呼需要座席手机号在腾讯云白名单内；
     * 座席使用 SIP / 网页坐席时可配置 false 走非手机外呼。
     *
     * @return true 表示强制手机外呼（默认）
     */
    private boolean forceUseMobile() {
        return !"false".equalsIgnoreCase(config("platform.tencent.forceUseMobile", "true"));
    }

    /**
     * 把腾讯云错误码翻译成可操作的提示，避免运营看不懂原始报错。
     *
     * @param code 错误码
     * @param message 原始错误信息
     * @param callee 已格式化后的被叫号码
     * @param caller 已格式化后的主叫号码
     * @param staffMobile 座席手机号（可能为空）
     * @return 面向用户的提示
     */
    private String friendlyError(String code, String message, String callee, String caller, String staffMobile) {
        if (code.contains("NotInWhiteList")) {
            String mobile = staffMobile == null || staffMobile.isEmpty()
                    ? "（腾讯云控制台里该座席绑定的手机号）" : staffMobile;
            return "腾讯云联络中心拒绝外呼：" + code + " " + message
                    + "。腾讯云该外呼接口仅支持手机外呼，必须先把座席手机号 " + mobile
                    + " 加入手机外呼白名单（腾讯云联络中心控制台 → 号码管理/座席管理 → 手机外呼白名单），"
                    + "操作文档：https://cloud.tencent.com/document/product/679/73536";
        }
        if (code.contains("UnsupportedOperation") && message != null && message.contains("IsForceUseMobile")) {
            return "腾讯云联络中心拒绝外呼：" + code + " " + message
                    + "（该接口只支持手机外呼，请把系统配置 platform.tencent.forceUseMobile 改回 true）";
        }
        if (code.contains("InvalidParameterValue") && message != null && message.contains("0086")) {
            return "腾讯云联络中心拒绝外呼：" + code + " " + message
                    + "（系统提交的号码为 Callee=" + callee + "、Caller=" + caller + "，若仍报此错请检查号码是否为境外号）";
        }
        if (code.contains("FailedOperation.NumberNotExist") || code.contains("NumberNotBind")) {
            return "腾讯云联络中心拒绝外呼：" + code + " " + message
                    + "（主叫号码 " + caller + " 未绑定到应用 SdkAppId=" + config("platform.tencent.sdkAppId", "")
                    + "，请在控制台绑定外显号码，并填入 platform.tencent.caller）";
        }
        return "腾讯云联络中心拒绝外呼：" + code + " " + message;
    }

    /**
     * 生成 UTC 日期（yyyy-MM-dd），供 TC3 签名使用。
     *
     * @param timestampSeconds 秒级时间戳
     * @return UTC 日期字符串
     */
    private String utcDate(long timestampSeconds) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date(timestampSeconds * 1000L));
    }

    /**
     * 计算 SHA-256 摘要并转十六进制小写字符串。
     *
     * @param text 原文
     * @return 十六进制摘要
     * @throws Exception 摘要算法异常
     */
    private String sha256Hex(String text) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return toHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    /**
     * 计算 HMAC-SHA256。
     *
     * @param key 密钥
     * @param text 原文
     * @return 摘要字节
     * @throws Exception 算法异常
     */
    private byte[] hmacSha256(byte[] key, String text) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 字节数组转十六进制小写字符串。
     *
     * @param bytes 字节数组
     * @return 十六进制字符串
     */
    private String toHex(byte[] bytes) {
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            builder.append(Character.forDigit((value >> 4) & 0xF, 16));
            builder.append(Character.forDigit(value & 0xF, 16));
        }
        return builder.toString();
    }
}
