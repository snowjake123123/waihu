package com.huake.erp.wh;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 久火外呼平台独立服务启动类
 * 与 ERP 主服务共用同一用户体系与数据库，独立部署、独立发版
 *
 * @author mcf
 * @since 2026-11-20
 */
@EnableScheduling
@SpringBootApplication(scanBasePackages = "com.huake.erp")
@MapperScan("com.huake.erp.wh.dao.mapper")
public class WhPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(WhPlatformApplication.class, args);
    }
}
