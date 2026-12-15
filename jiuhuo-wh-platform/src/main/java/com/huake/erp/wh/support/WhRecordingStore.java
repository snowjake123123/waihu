package com.huake.erp.wh.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.entity.WhConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/**
 * 通话录音本地存储。
 *
 * <p>外呼平台自身不生产录音文件，线路侧回传的录音一般挂在第三方 URL 上；
 * 手工导入的录音没有公网地址，这里落到本机磁盘，再由受鉴权的接口流式读取，
 * 避免把录音目录直接暴露成静态资源。</p>
 *
 * <p>目录来自 wh_config 的 recording.storage.dir，默认 ${user.dir}/data/recordings。</p>
 *
 * @author mcf
 * @since 2026-11-24
 */
@Component
public class WhRecordingStore {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhRecordingStore.class);

    /** 保存在 wh_call_record.recording_url 里的本地标记前缀 */
    public static final String LOCAL_PREFIX = "local:";

    @Resource
    private WhConfigMapper whConfigMapper;

    /**
     * 保存录音文件。
     *
     * @param recordId     通话记录id
     * @param originalName 原始文件名，用于取扩展名
     * @param bytes        文件内容
     * @return 存储 key，形如 {recordId}/{时间戳}_{随机}.mp3
     */
    public String save(Long recordId, String originalName, byte[] bytes) throws IOException {
        String ext = extension(originalName);
        String name = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date())
                + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8) + ext;
        Path dir = baseDir().resolve(String.valueOf(recordId));
        Files.createDirectories(dir);
        Path target = dir.resolve(name);
        Files.write(target, bytes);
        LOGGER.info("录音已保存：{}（{} 字节）", target, bytes.length);
        return recordId + "/" + name;
    }

    /**
     * 读取录音内容。
     */
    public byte[] read(String key) throws IOException {
        Path path = resolveSafe(key);
        if (!Files.exists(path)) {
            throw new IOException("录音文件不存在：" + key);
        }
        return Files.readAllBytes(path);
    }

    /**
     * 录音是否存在。
     */
    public boolean exists(String key) {
        try {
            return Files.exists(resolveSafe(key));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 删除录音，文件不存在时忽略。
     */
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolveSafe(key));
        } catch (Exception e) {
            LOGGER.warn("删除录音失败：{}，{}", key, e.getMessage());
        }
    }

    /**
     * 按文件名推断 MIME，用于播放与识别。
     */
    public String mimeType(String key) {
        String ext = extension(key);
        switch (ext.toLowerCase(Locale.ROOT)) {
            case ".mp3":
                return "audio/mpeg";
            case ".wav":
                return "audio/wav";
            case ".m4a":
                return "audio/mp4";
            case ".aac":
                return "audio/aac";
            case ".amr":
                return "audio/amr";
            case ".ogg":
            case ".opus":
                return "audio/ogg";
            case ".flac":
                return "audio/flac";
            case ".silk":
                return "audio/silk";
            default:
                return "audio/mpeg";
        }
    }

    /**
     * 是否是本平台保存的录音地址。
     */
    public boolean isLocal(String url) {
        return url != null && url.startsWith(LOCAL_PREFIX);
    }

    /**
     * 从本地标记地址里取出存储 key。
     */
    public String keyOf(String url) {
        if (!isLocal(url)) {
            return null;
        }
        return url.substring(LOCAL_PREFIX.length());
    }

    private Path baseDir() {
        String dir = config("recording.storage.dir", "");
        if (dir.isEmpty()) {
            dir = System.getProperty("user.dir") + "/data/recordings";
        }
        return Paths.get(dir).toAbsolutePath().normalize();
    }

    private Path resolveSafe(String key) throws IOException {
        if (key == null || key.isEmpty() || key.contains("..") || key.contains("\\")) {
            throw new IOException("非法的录音标识");
        }
        Path base = baseDir();
        Path path = base.resolve(key).normalize();
        if (!path.startsWith(base)) {
            throw new IOException("非法的录音路径");
        }
        return path;
    }

    private String extension(String name) {
        if (name == null) {
            return ".mp3";
        }
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return ".mp3";
        }
        String ext = name.substring(dot).toLowerCase(Locale.ROOT);
        // 只允许常见音频扩展名，避免奇怪后缀落盘
        if (ext.matches("\\.(mp3|wav|m4a|aac|amr|ogg|opus|flac|silk)")) {
            return ext;
        }
        return ".mp3";
    }

    private String config(String key, String defaultValue) {
        LambdaQueryWrapper<WhConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhConfig::getConfigKey, key).last("limit 1");
        WhConfig config = whConfigMapper.selectOne(wrapper);
        if (config == null || config.getConfigValue() == null || config.getConfigValue().trim().isEmpty()) {
            return defaultValue;
        }
        return config.getConfigValue().trim();
    }
}
