package com.huake.erp.wh.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 后处理执行线程池。
 *
 * <p>ASR 与 AI 各自独立线程池，互不抢占；队列满时直接拒绝（AbortPolicy），
 * 任务保持 PENDING 由扫描器下一轮重试，绝不丢任务。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Configuration
public class WhPostcallExecutorConfig {

    @Bean("postcallAsrExecutor")
    public Executor postcallAsrExecutor(@Value("${wh.postcall.asr-pool-size:4}") int poolSize) {
        return buildPool("postcall-asr", poolSize);
    }

    @Bean("postcallAiExecutor")
    public Executor postcallAiExecutor(@Value("${wh.postcall.ai-pool-size:2}") int poolSize) {
        return buildPool("postcall-ai", poolSize);
    }

    private Executor buildPool(String prefix, int poolSize) {
        int size = Math.max(1, poolSize);
        AtomicInteger seq = new AtomicInteger();
        return new ThreadPoolExecutor(size, size, 60L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(size * 10),
                runnable -> {
                    Thread thread = new Thread(runnable, prefix + "-" + seq.incrementAndGet());
                    thread.setDaemon(true);
                    return thread;
                },
                new ThreadPoolExecutor.AbortPolicy());
    }
}
