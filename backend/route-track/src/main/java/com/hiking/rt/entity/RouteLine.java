package com.hiking.rt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.locationtech.jts.geom.LineString;

import java.math.BigDecimal;
import java.time.Instant;

/** 预设路线（表名 route）。geom 为 WGS-84 LineString。 */
@Entity
@Table(name = "route")
@Getter
@Setter
public class RouteLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** EASY / MEDIUM / HARD / EXTREME */
    @Column(nullable = false)
    private String difficulty = "MEDIUM";

    @Column(columnDefinition = "text")
    private String description;

    @Column(columnDefinition = "geometry(LineString,4326)")
    private LineString geom;

    @Column(name = "distance_m")
    private BigDecimal distanceM;

    /** ACTIVE / DISABLED */
    @Column(nullable = false)
    private String status = "ACTIVE";

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;
}