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
 * 站内通知（R13 状态变更 / R17 预警 / R27 超时升级）。
 * 短信与厂商推送通道需要第三方资质，本版本统一落站内消息，App 轮询展示。
 */
@Entity
@Table(name = "notification")
@Getter
@Setter
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** FILING_STATUS / WARNING / WARNING_CORRECT / TIMEOUT / EMERGENCY_CONTACT / FEEDBACK */
    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    /** FILING / WARNING / ANOMALY / FEEDBACK */
    @Column(name = "ref_type")
    private String refType;

    @Column(name = "ref_id")
    private Long refId;

    /** UNREAD / READ */
    @Column(nullable = false)
    private String status = "UNREAD";

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "read_at")
    private Instant readAt;
}