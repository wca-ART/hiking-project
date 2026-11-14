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
 * 预警。routeId 为空表示影响全域；发布时按有效备案匹配并写 warning_hit。
 */
@Entity
@Table(name = "warning")
@Getter
@Setter
public class Warning {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** WEATHER / ROCKFALL / ROAD / OTHER */
    @Column(nullable = false)
    private String type;

    /** LOW / MEDIUM / HIGH */
    @Column(nullable = false)
    private String level = "MEDIUM";

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "route_id")
    private Long routeId;

    /** DRAFT / PENDING_CONFIRM / PUBLISHED / RETRACTED / CORRECTED */
    @Column(nullable = false)
    private String status = "DRAFT";

    @Column(name = "valid_from")
    private Instant validFrom;

    @Column(name = "valid_to")
    private Instant validTo;

    @Column(name = "published_at")
    private Instant publishedAt;

    /** MANUAL / WEATHER（R21 天气源自动生成） */
    @Column(nullable = false)
    private String source = "MANUAL";

    /** 更正来源：原始预警 id（R18） */
    @Column(name = "corrected_from")
    private Long correctedFrom;

    @Column(name = "corrected_at")
    private Instant correctedAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;
}