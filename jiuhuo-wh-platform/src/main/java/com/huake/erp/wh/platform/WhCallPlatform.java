package com.huake.erp.wh.platform;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 外呼线路平台适配接口。
 *
 * <p>把「在 ERP 内点拨打」与「具体走哪条线路」解耦：</p>
 * <ul>
 *     <li>MOCK —— 本地联调，直接受理不产生真实呼叫（默认）；</li>
 *     <li>ALI_CCC —— 阿里云云呼叫中心，坐席外呼 MakeCall，需 AK 与呼叫中心实例；</li>
 *     <li>GENERIC_HTTP —— 通用 HTTP 线路网关，把呼叫请求 POST 给企业自研或第三方网关。</li>
 * </ul>
 *
 * <p>平台类型由配置 {@code platform.type} 决定，旧的 ALI_CC 值按 MOCK 处理，避免误拨真实号码。</p>
 *
 * @author mcf
 * @since 2026-11-15
 */
public interface WhCallPlatform {

    /**
     * 平台类型标识。
     *
     * @return MOCK / ALI_CCC / GENERIC_HTTP
     */
    String type();

    /**
     * 是否已完成真实呼叫所需的配置。
     *
     * @return true 表示可直接发起真实呼叫
     */
    boolean configured();

    /**
     * 平台说明，用于前端展示当前是联调模式还是真实线路。
     *
     * @return 提示文案
     */
    String describe();

    /**
     * 发起呼叫。
     *
     * @param request 呼叫请求（通话编号、坐席外显号码、被叫号码、录音提示音）
     * @return 受理结果
     */
    DialResult dial(DialRequest request);

    /**
     * 挂断（线路侧主动释放，可选实现）。
     *
     * @param platformCallId 平台侧通话 ID
     * @return true 表示挂断成功或平台不支持时按成功处理
     */
    default boolean hangup(String platformCallId) {
        return true;
    }

    /**
     * 呼叫入参。
     */
    class DialRequest {

        private String callNo;

        private Long recordId;

        private String callerPhone;

        private String calleePhone;

        private String recordingPrompt;

        public String getCallNo() {
            return callNo;
        }

        public void setCallNo(String callNo) {
            this.callNo = callNo;
        }

        public Long getRecordId() {
            return recordId;
        }

        public void setRecordId(Long recordId) {
            this.recordId = recordId;
        }

        public String getCallerPhone() {
            return callerPhone;
        }

        public void setCallerPhone(String callerPhone) {
            this.callerPhone = callerPhone;
        }

        public String getCalleePhone() {
            return calleePhone;
        }

        public void setCalleePhone(String calleePhone) {
            this.calleePhone = calleePhone;
        }

        public String getRecordingPrompt() {
            return recordingPrompt;
        }

        public void setRecordingPrompt(String recordingPrompt) {
            this.recordingPrompt = recordingPrompt;
        }
    }

    /**
     * 呼叫受理结果。
     */
    class DialResult {

        private boolean accepted;

        private String platformCallId;

        private String message;

        private Map<String, Object> raw = new LinkedHashMap<>();

        public static DialResult ok(String platformCallId, String message) {
            DialResult result = new DialResult();
            result.setAccepted(true);
            result.setPlatformCallId(platformCallId);
            result.setMessage(message);
            return result;
        }

        public static DialResult fail(String message) {
            DialResult result = new DialResult();
            result.setAccepted(false);
            result.setMessage(message);
            return result;
        }

        public boolean isAccepted() {
            return accepted;
        }

        public void setAccepted(boolean accepted) {
            this.accepted = accepted;
        }

        public String getPlatformCallId() {
            return platformCallId;
        }

        public void setPlatformCallId(String platformCallId) {
            this.platformCallId = platformCallId;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public Map<String, Object> getRaw() {
            return raw;
        }

        public void setRaw(Map<String, Object> raw) {
            this.raw = raw;
        }
    }
}
