package com.hiking.boot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 唯一启动入口。各领域模块（afw / rt / anomaly）没有启动类，
 * 由这里统一扫描 com.hiking 包。
 */
@SpringBootApplication(scanBasePackages = "com.hiking")
@EnableJpaRepositories(basePackages = "com.hiking")
@EntityScan(basePackages = "com.hiking")
@EnableScheduling
public class HikingApplication {

    public static void main(String[] args) {
        SpringApplication.run(HikingApplication.class, args);
    }
}