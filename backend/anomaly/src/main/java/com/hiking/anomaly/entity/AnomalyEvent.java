package com.hiking.anomaly.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * 异常事件。唯一索引 uq_anomaly_open_once(filing_id, type) where status='OPEN'
 * 保证同一备案同一类型只有一条未处理事件，不会每分钟刷一条。
 */
@Entity
@Table(name = "anomaly_event")
@Getter
@Setter
public class AnomalyEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "filing_id", nullable = false)
    private Long filingId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** TIMEOUT / DEVIATION / STILL */
    @Column(nullable = false)
    private String type;

    /** LOW / MEDIUM / HIGH */
    @Column(nullable = false)
    private String severity = "MEDIUM";

    /** OPEN / ACKED / CLOSED */
    @Column(nullable = false)
    private String status = "OPEN";

    @Column(columnDefinition = "text")
    private String detail;

    /** 排序用：HIGH=3 / MEDIUM=2 / LOW=1（R30 按严重程度排序） */
    @Column(name = "severity_rank", nullable = false)
    private Short severityRank = 2;

    @Column(name = "triggered_at", nullable = false)
    private Instant triggeredAt = Instant.now();

    @Column(name = "disposed_at")
    private Instant disposedAt;

    @Column(name = "dispose_note", columnDefinition = "text")
    private String disposeNote;

    @Column(name = "dispose_by")
    private Long disposeBy;
}