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
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 语音转写客户端（DashScope 多模态接口，默认 qwen3-asr-flash）。
 *
 * <p>配置项来自 wh_config，未配置时回落到 AI 分析所用的同一套 BaseUrl/Key：</p>
 * <ul>
 *     <li>asr.enabled —— 是否启用，默认 true；</li>
 *     <li>asr.endpoint —— 完整识别地址，默认百炼多模态生成接口；</li>
 *     <li>asr.apiKey —— 识别密钥，默认复用 ai.apiKey；</li>
 *     <li>asr.model —— 模型名，默认 qwen3-asr-flash；</li>
 *     <li>asr.timeoutMs —— 超时毫秒，默认 120000；</li>
 *     <li>asr.maxBytes —— 单次识别音频上限，默认 12MB（超限提示压缩后再传）。</li>
 * </ul>
 *
 * @author mcf
 * @since 2026-11-24
 */
@Component
public class WhAsrClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhAsrClient.class);

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final String DEFAULT_ENDPOINT =
            "https://dashscope.aliyuncs.com/api/v1/services/aigc/multimodal-generation/generation";

    private static final String DEFAULT_MODEL = "qwen3-asr-flash";

    @Resource
    private WhConfigMapper whConfigMapper;

    /**
     * 读取配置项，空值回落到默认值。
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
     * 是否具备识别条件（开关打开且拿到密钥）。
     */
    public boolean available() {
        boolean enabled = !"false".equalsIgnoreCase(config("asr.enabled", "true"));
        return enabled && !"".equals(apiKey());
    }

    /**
     * 当前识别模型名，写入转写记录用于溯源。
     */
    public String model() {
        return config("asr.model", DEFAULT_MODEL);
    }

    /**
     * 识别一段音频。
     *
     * @param audio    音频字节
     * @param mimeType 音频 MIME，用于 data URI
     * @return 识别出的文本，可能为空串（整段静音/无人声）
     * @throws Exception 网络异常、鉴权失败、音频超限或返回格式异常
     */
    public String transcribe(byte[] audio, String mimeType) throws Exception {
        if (audio == null || audio.length == 0) {
            throw new IllegalArgumentException("音频文件为空");
        }
        long maxBytes = 12L * 1024 * 1024;
        try {
            maxBytes = Long.parseLong(config("asr.maxBytes", String.valueOf(maxBytes)));
        } catch (NumberFormatException ignored) {
            // 保持默认 12MB
        }
        if (audio.length > maxBytes) {
            throw new IllegalArgumentException("音频约 " + (audio.length / 1024 / 1024)
                    + "MB，超过单次识别上限 " + (maxBytes / 1024 / 1024) + "MB，请压缩后重新导入");
        }
        String apiKey = apiKey();
        if (apiKey.isEmpty()) {
            throw new IllegalStateException("未配置语音识别密钥（asr.apiKey 或 ai.apiKey）");
        }
        String endpoint = config("asr.endpoint", DEFAULT_ENDPOINT);
        String mime = (mimeType == null || mimeType.isEmpty()) ? "audio/wav" : mimeType;
        String dataUri = "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(audio);

        Map<String, Object> audioPart = new LinkedHashMap<>(2);
        audioPart.put("audio", dataUri);
        Map<String, Object> message = new LinkedHashMap<>(3);
        message.put("role", "user");
        message.put("content", Arrays.asList(audioPart));
        Map<String, Object> input = new LinkedHashMap<>(1);
        input.put("messages", Arrays.asList(message));

        Map<String, Object> payload = new LinkedHashMap<>(3);
        payload.put("model", model());
        payload.put("input", input);

        String body = OBJECT_MAPPER.writeValueAsString(payload);

        int timeout = 120000;
        try {
            timeout = Integer.parseInt(config("asr.timeoutMs", "120000"));
        } catch (NumberFormatException ignored) {
            timeout = 120000;
        }

        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15000);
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
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        text.append(line);
                    }
                }
            }
            if (status >= 400) {
                throw new IllegalStateException("语音识别返回 HTTP " + status + "：" + brief(text.toString()));
            }
            JsonNode json = OBJECT_MAPPER.readTree(text.toString());
            JsonNode content = json.path("output").path("choices").path(0).path("message").path("content");
            String result = "";
            if (content.isArray()) {
                for (JsonNode item : content) {
                    JsonNode node = item.path("text");
                    if (!node.isMissingNode() && !node.isNull()) {
                        result = result + node.asText();
                    }
                }
            } else if (content.isTextual()) {
                result = content.asText();
            }
            LOGGER.info("语音识别完成，模型={}，音频={}KB，文本={}字", model(), audio.length / 1024, result.length());
            return result.trim();
        } finally {
            connection.disconnect();
        }
    }

    private String apiKey() {
        String key = config("asr.apiKey", "");
        if (!key.isEmpty()) {
            return key;
        }
        return config("ai.apiKey", "");
    }

    private String brief(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > 300 ? text.substring(0, 300) + "..." : text;
    }
}
