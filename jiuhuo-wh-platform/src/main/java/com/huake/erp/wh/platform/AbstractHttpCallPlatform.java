package com.huake.erp.wh.platform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import javax.annotation.Resource;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * HTTP 型外呼平台的公共底座：解析线路配置（按租户/组织）、发起 HTTP 请求、解析 JSON。
 *
 * @author mcf
 * @since 2026-11-15
 */
public abstract class AbstractHttpCallPlatform implements WhCallPlatform {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Resource
    private WhPlatformResolver whPlatformResolver;

    /**
     * 读取配置项，未配置时返回默认值。
     *
     * <p>解析顺序：当前租户/组织绑定的应用（wh_platform_app）→ 按租户过滤的 wh_config →
     * 全局 wh_config → 默认值，详见 {@link WhPlatformResolver}。</p>
     *
     * @param key 配置键
     * @param defaultValue 默认值
     * @return 配置值
     */
    protected String config(String key, String defaultValue) {
        return whPlatformResolver.config(key, defaultValue);
    }

    /**
     * 发起 GET 请求。
     *
     * @param url 完整 URL（含查询参数）
     * @param timeoutMs 超时毫秒
     * @return 响应体文本
     * @throws Exception 网络或协议异常
     */
    protected String httpGet(String url, int timeoutMs) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(timeoutMs);
            connection.setReadTimeout(timeoutMs);
            return readBody(connection);
        } finally {
            connection.disconnect();
        }
    }

    /**
     * 发起 JSON POST 请求。
     *
     * @param url 目标地址
     * @param jsonBody JSON 请求体
     * @param bearerToken 可选的 Bearer Token
     * @param timeoutMs 超时毫秒
     * @return 响应体文本
     * @throws Exception 网络或协议异常
     */
    protected String httpPostJson(String url, String jsonBody, String bearerToken, int timeoutMs) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(timeoutMs);
            connection.setReadTimeout(timeoutMs);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json;charset=utf-8");
            if (bearerToken != null && !bearerToken.isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + bearerToken);
            }
            try (OutputStream outputStream = connection.getOutputStream()) {
                outputStream.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }
            return readBody(connection);
        } finally {
            connection.disconnect();
        }
    }

    /**
     * 发起带自定义请求头的 JSON POST 请求（腾讯云 TC3 签名等场景使用）。
     *
     * @param url 目标地址
     * @param jsonBody JSON 请求体
     * @param headers 自定义请求头，可为空
     * @param timeoutMs 超时毫秒
     * @return 响应体文本
     * @throws Exception 网络或协议异常
     */
    protected String httpPostJson(String url, String jsonBody, Map<String, String> headers, int timeoutMs)
            throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(timeoutMs);
            connection.setReadTimeout(timeoutMs);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json;charset=utf-8");
            if (headers != null) {
                for (Map.Entry<String, String> entry : headers.entrySet()) {
                    connection.setRequestProperty(entry.getKey(), entry.getValue());
                }
            }
            try (OutputStream outputStream = connection.getOutputStream()) {
                outputStream.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }
            return readBody(connection);
        } finally {
            connection.disconnect();
        }
    }

    private String readBody(HttpURLConnection connection) throws Exception {
        int status = connection.getResponseCode();
        InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
        StringBuilder body = new StringBuilder();
        if (stream != null) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    body.append(line);
                }
            }
        }
        if (status >= 400) {
            throw new IllegalStateException("线路平台返回 HTTP " + status + "：" + body);
        }
        return body.toString();
    }

    /**
     * 把对象序列化为 JSON。
     *
     * @param value 对象
     * @return JSON 文本
     */
    protected String toJson(Object value) {
        try {
            return OBJECT_MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("请求报文序列化失败", e);
        }
    }

    /**
     * 解析 JSON 响应。
     *
     * @param body 响应文本
     * @return JSON 节点；解析失败返回 null
     */
    protected JsonNode parseJson(String body) {
        try {
            return OBJECT_MAPPER.readTree(body);
        } catch (Exception e) {
            return null;
        }
    }
}
