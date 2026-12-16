package com.huake.erp.wh.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import javax.annotation.Resource;

/**
 * 远端录音本地化。
 *
 * <p>线路侧回传的录音一般挂在第三方 URL 上，ASR 需要公网可读或本平台可读的稳定来源，
 * 因此转写前先把远端录音下载进 {@link WhRecordingStore}，再由受鉴权的本地文件读取转写。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Component
public class WhRecordingLocalizer {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhRecordingLocalizer.class);

    /** 单条录音下载上限 30MB，与手工导入保持一致 */
    private static final long MAX_BYTES = 30L * 1024 * 1024;

    @Resource
    private WhRecordingStore whRecordingStore;

    @Resource
    @Qualifier("whRestTemplate")
    private RestTemplate whRestTemplate;

    /**
     * 判断是否可直接读取（已是平台本地文件）。
     */
    public boolean isLocal(String url) {
        return whRecordingStore.isLocal(url);
    }

    /**
     * 把远端录音下载到本地。
     *
     * @param recordId 通话记录id
     * @param url      远端录音地址
     * @return 本地标记地址 {@code local:{key}}
     * @throws Exception 下载失败、文件为空或超限
     */
    public String localize(Long recordId, String url) throws Exception {
        if (whRecordingStore.isLocal(url)) {
            return url;
        }
        if (url == null || url.trim().isEmpty()) {
            throw new IllegalArgumentException("通话没有录音地址");
        }
        HttpHeaders headers = new HttpHeaders();
        // 部分线路的录音地址必须带浏览器 UA 才允许下载
        headers.set(HttpHeaders.USER_AGENT, "Mozilla/5.0 (compatible; JiuHuoCloudCall/1.0)");
        ResponseEntity<byte[]> response = whRestTemplate.exchange(url.trim(), HttpMethod.GET,
                new HttpEntity<>(headers), byte[].class);
        byte[] body = response.getBody();
        if (body == null || body.length == 0) {
            throw new IllegalStateException("录音下载为空");
        }
        if (body.length > MAX_BYTES) {
            throw new IllegalStateException("录音约 " + (body.length / 1024 / 1024) + "MB，超过下载上限 30MB");
        }
        String key = whRecordingStore.save(recordId, fileNameOf(url), body);
        String localUrl = WhRecordingStore.LOCAL_PREFIX + key;
        LOGGER.info("远端录音已本地化：recordId={} url={} 本地={} 大小={}字节",
                recordId, url, localUrl, body.length);
        return localUrl;
    }

    /**
     * 从 URL 里取文件名（去掉查询串），取不到时返回 null 交给存储层补默认扩展名。
     */
    private String fileNameOf(String url) {
        String path = url;
        int query = path.indexOf('?');
        if (query >= 0) {
            path = path.substring(0, query);
        }
        int slash = path.lastIndexOf('/');
        String name = slash >= 0 ? path.substring(slash + 1) : path;
        return name.isEmpty() ? null : name;
    }
}
