package com.hiking.anomaly.scheduler;

import com.hiking.anomaly.service.AnomalyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 每分钟扫一轮异常。单机部署够用；多实例时改成 ShedLock 或 MQ 触发。
 * 关闭开关：hiking.anomaly.enabled=false。
 */
@Component
public class AnomalyScanJob {

    private static final Logger log = LoggerFactory.getLogger(AnomalyScanJob.class);

    private final AnomalyService anomalyService;

    public AnomalyScanJob(AnomalyService anomalyService) {
        this.anomalyService = anomalyService;
    }

    @Scheduled(initialDelayString = "${hiking.anomaly.initial-delay-ms:30000}",
            fixedDelayString = "${hiking.anomaly.scan-ms:60000}")
    public void scan() {
        try {
            anomalyService.scan();
        } catch (Exception e) {
            log.error("异常扫描失败", e);
        }
    }
}