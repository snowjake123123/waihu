package com.huake.erp.wh.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.entity.WhConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * OpenAI 兼容大模型调用客户端（阿里云百炼专属端点等）。
 *
 * <p>配置项来自 wh_config：</p>
 * <ul>
 *     <li>ai.analysis.enabled —— 是否启用 AI 分析；</li>
 *     <li>ai.baseUrl —— 兼容模式地址，例如 https://xxx/compatible-mode/v1；</li>
 *     <li>ai.apiKey —— 调用密钥；</li>
 *     <li>ai.model —— 模型名，例如 qwen3.8-flash；</li>
 *     <li>ai.timeoutMs —— 超时毫秒，默认 30000。</li>
 * </ul>
 *
 * @author mcf
 * @since 2026-11-18
 */
@Component
public class WhAiClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhAiClient.class);

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Resource
    private WhConfigMapper whConfigMapper;

    /**
     * 读取配置项。
     *
     * @param key 配置键
     * @param defaultValue 默认值
     * @return 配置值
     */
    public String config(String key, String defaultValue) {
        LambdaQueryWrapper<WhConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhConfig::getConfigKey, key).last("limit 1");
        WhConfig config = whConfigMapper.selectOne(wrapper);
        if (config == null || config.getConfigValue() == null || config.getConfigValue().trim().isEmpty()) {
            return defaultValue;
        }
        return config.getConfigValue().trim();
    }

    /**
     * 是否已具备调用条件（开关打开且有地址、密钥、模型）。
     *
     * @return true 表示可直接调用
     */
    public boolean available() {
        boolean enabled = !"false".equalsIgnoreCase(config("ai.analysis.enabled", "true"));
        return enabled
                && !config("ai.baseUrl", "").isEmpty()
                && !config("ai.apiKey", "").isEmpty()
                && !config("ai.model", "").isEmpty();
    }

    /**
     * 当前使用的模型名。
     *
     * @return 模型名
     */
    public String model() {
        return config("ai.model", "qwen3.8-flash");
    }

    /**
     * 当前配置的调用超时毫秒。
     *
     * @return 超时毫秒，默认 30000
     */
    public int timeoutMs() {
        try {
            return Integer.parseInt(config("ai.timeoutMs", "30000"));
        } catch (NumberFormatException ignored) {
            return 30000;
        }
    }

    /**
     * 用指定参数发起一次模型连通性测试（不落库，不影响正式分析）。
     *
     * @param baseUrl   表单里的 BaseUrl，留空回退已保存配置
     * @param apiKey    表单里的 API Key，留空回退已保存配置
     * @param model     表单里的模型名，留空回退已保存配置
     * @param timeoutMs 表单里的超时毫秒，留空回退已保存配置
     * @return 测试结果：success / model / latencyMs / reply / message
     */
    public Map<String, Object> test(String baseUrl, String apiKey, String model, Integer timeoutMs) {
        long start = System.currentTimeMillis();
        String useBaseUrl = hasText(baseUrl) ? baseUrl.trim() : config("ai.baseUrl", "");
        String useApiKey = hasText(apiKey) ? apiKey.trim() : config("ai.apiKey", "");
        String useModel = hasText(model) ? model.trim() : model();
        int timeout = timeoutMs != null && timeoutMs > 0 ? timeoutMs : timeoutMs();
        // 测试本身要快速反馈，最长等 20 秒，避免把页面卡住
        timeout = Math.min(timeout, 20000);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("model", useModel);
        result.put("baseUrl", useBaseUrl);
        result.put("timeoutMs", timeout);
        try {
            if (!hasText(useBaseUrl)) {
                throw new IllegalStateException("未配置模型 BaseUrl");
            }
            if (!hasText(useApiKey)) {
                throw new IllegalStateException("未配置 API Key");
            }
            if (!hasText(useModel)) {
                throw new IllegalStateException("未配置模型名称");
            }
            String reply = chatWith(useBaseUrl, useApiKey, useModel, timeout,
                    "你是外呼质检助手，只输出用户要求的内容，不加任何解释。",
                    "这是一次连通性测试，请只回复四个字：模型可用", 32);
            result.put("success", true);
            result.put("reply", reply);
            result.put("message", "模型可用");
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            if (message.length() > 600) {
                message = message.substring(0, 600) + "...";
            }
            String friendly = friendly(message);
            if (!friendly.equals(message)) {
                message = friendly + "（原始返回：" + message + "）";
            }
            result.put("success", false);
            result.put("message", message);
            LOGGER.warn("AI 连通性测试失败，模型={}，原因={}", useModel, message);
        }
        result.put("latencyMs", System.currentTimeMillis() - start);
        return result;
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    /**
     * 把常见失败翻译成可操作的提示，便于在配置页直接定位问题。
     *
     * @param message 原始异常信息
     * @return 友好提示，未命中则原样返回
     */
    private String friendly(String message) {
        String lower = message == null ? "" : message.toLowerCase();
        if (lower.contains("invalid_api_key") || message.contains("HTTP 401")) {
            return "API Key 无效或已过期，请到模型服务控制台确认密钥与 BaseUrl、模型属于同一账号后重试";
        }
        if (message.contains("HTTP 403")) {
            return "接口拒绝访问（HTTP 403），请确认密钥权限、模型是否已开通";
        }
        if (message.contains("HTTP 404")) {
            return "BaseUrl 或模型名称不正确（HTTP 404），请确认地址以 /v1 结尾、模型名与服务端一致";
        }
        if (message.contains("HTTP 429")) {
            return "调用频率或额度受限（HTTP 429），请稍后重试或检查账号配额";
        }
        if (lower.contains("timed out") || lower.contains("timeout")) {
            return "调用超时，请检查 BaseUrl 是否可达、网络与代理设置";
        }
        if (lower.contains("unknownhost") || lower.contains("connection refused")) {
            return "无法连接模型服务，请检查 BaseUrl 域名与端口";
        }
        return message;
    }

    /**
     * 发起一次对话补全调用。
     *
     * @param systemPrompt 系统提示词
     * @param userPrompt 用户提示词
     * @return 模型返回的文本内容
     * @throws Exception 网络异常、鉴权失败或返回格式异常
     */
    public String chat(String systemPrompt, String userPrompt) throws Exception {
        return chatWith(config("ai.baseUrl", ""), config("ai.apiKey", ""), model(), timeoutMs(),
                systemPrompt, userPrompt, null);
    }

    /**
     * 用显式参数发起一次对话补全调用。
     *
     * @param baseUrl      兼容模式地址
     * @param apiKey       调用密钥
     * @param model        模型名
     * @param timeout      超时毫秒
     * @param systemPrompt 系统提示词
     * @param userPrompt   用户提示词
     * @param maxTokens    最大输出 tokens，null 表示不限制
     * @return 模型返回的文本内容
     * @throws Exception 网络异常、鉴权失败或返回格式异常
     */
    public String chatWith(String baseUrl, String apiKey, String model, int timeout,
                           String systemPrompt, String userPrompt, Integer maxTokens) throws Exception {
        if (baseUrl == null || baseUrl.trim().isEmpty() || apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalStateException("AI 分析未配置 BaseUrl 或 API Key");
        }
        String url = baseUrl.endsWith("/") ? baseUrl + "chat/completions" : baseUrl + "/chat/completions";

        Map<String, Object> message1 = new LinkedHashMap<>();
        message1.put("role", "system");
        message1.put("content", systemPrompt);
        Map<String, Object> message2 = new LinkedHashMap<>();
        message2.put("role", "user");
        message2.put("content", userPrompt);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("messages", java.util.Arrays.asList(message1, message2));
        payload.put("temperature", 0.3);
        payload.put("stream", false);
        if (maxTokens != null && maxTokens > 0) {
            payload.put("max_tokens", maxTokens);
        }
        String body = OBJECT_MAPPER.writeValueAsString(payload);

        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(timeout);
            connection.setReadTimeout(timeout);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json;charset=utf-8");
            connection.setRequestProperty("Authorization", "Bearer " + apiKey);
            try (OutputStream outputStream = connection.getOutputStream()) {
                outputStream.write(body.getBytes(StandardCharsets.UTF_8));
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            StringBuilder text = new StringBuilder();
            if (stream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        text.append(line);
                    }
                }
            }
            if (status >= 400) {
                throw new IllegalStateException("AI 接口返回 HTTP " + status + "：" + text);
            }
            JsonNode json = OBJECT_MAPPER.readTree(text.toString());
            JsonNode content = json.path("choices").path(0).path("message").path("content");
            if (content.isMissingNode() || content.isNull()) {
                throw new IllegalStateException("AI 返回缺少 choices[0].message.content：" + text);
            }
            LOGGER.info("AI 调用完成，模型={}，tokens={}", model,
                    json.path("usage").path("total_tokens").asText("?"));
            return content.asText();
        } finally {
            connection.disconnect();
        }
    }
}
