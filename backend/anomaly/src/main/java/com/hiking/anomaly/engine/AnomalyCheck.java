package com.hiking.anomaly.engine;

import java.util.List;

/**
 * 一类异常判定。每个实现只负责「找出当前该报的事件」，
 * 是否已存在同类型未处理事件由 AnomalyService 统一去重。
 */
public interface AnomalyCheck {

    /** TIMEOUT / DEVIATION / STILL */
    String type();

    List<Detected> detect();

    /** 判定结果（还没落库）。 */
    record Detected(Long filingId, Long userId, String severity, String detail) {
    }
}