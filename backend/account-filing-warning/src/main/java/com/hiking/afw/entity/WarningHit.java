package com.hiking.afw.entity;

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
 * 预警触达记录：一条预警发给谁、发没发成功、有没有被确认阅读。
 * 管理端「触达率」统计就靠这张表。
 */
@Entity
@Table(name = "warning_hit")
@Getter
@Setter
public class WarningHit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "warning_id", nullable = false)
    private Long warningId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "filing_id")
    private Long filingId;

    /** SENT / ACKED / FAILED */
    @Column(nullable = false)
    private String status = "SENT";

    @Column(name = "fail_reason")
    private String failReason;

    @Column(name = "sent_at", insertable = false, updatable = false)
    private Instant sentAt;

    @Column(name = "acked_at")
    private Instant ackedAt;
}