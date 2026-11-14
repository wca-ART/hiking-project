package com.hiking.afw.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.locationtech.jts.geom.LineString;

import java.time.Instant;

/**
 * 备案单。状态机见 docs/contracts/enums.md，流转逻辑在 FilingStateMachine。
 * nextCheckInAt 是「下次应打卡时间」，异常引擎根据它判超时。
 */
@Entity
@Table(name = "filing")
@Getter
@Setter
public class Filing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "route_id")
    private Long routeId;

    /** 自定义路线（没选预设路线时才有值） */
    @Column(name = "custom_geom", columnDefinition = "geometry(LineString,4326)")
    private LineString customGeom;

    @Column(name = "plan_start_at", nullable = false)
    private Instant planStartAt;

    @Column(name = "plan_end_at", nullable = false)
    private Instant planEndAt;

    @Column(nullable = false)
    private String status = "DRAFT";

    @Column(name = "receipt_no")
    private String receiptNo;

    private String remark;

    @Column(name = "check_in_interval_min", nullable = false)
    private Integer checkInIntervalMin = 30;

    @Column(name = "next_check_in_at")
    private Instant nextCheckInAt;

    @Column(name = "last_check_in_at")
    private Instant lastCheckInAt;

    /** 最后一个上报轨迹点的位置与时间（R26：管理端「最后位置」） */
    @Column(name = "last_lng")
    private Double lastLng;

    @Column(name = "last_lat")
    private Double lastLat;

    @Column(name = "last_accuracy")
    private Double lastAccuracy;

    @Column(name = "last_reported_at")
    private Instant lastReportedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private Instant updatedAt;
}