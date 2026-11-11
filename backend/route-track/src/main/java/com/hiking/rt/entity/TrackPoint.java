package com.hiking.rt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.locationtech.jts.geom.Point;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 原始轨迹点。client_point_id 由 App 生成，保证补传幂等
 * （唯一约束 filing_id + client_point_id）。
 */
@Entity
@Table(name = "track_point")
@Getter
@Setter
public class TrackPoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "filing_id", nullable = false)
    private Long filingId;

    @Column(nullable = false)
    private Integer seq;

    @Column(columnDefinition = "geometry(Point,4326)")
    private Point geom;

    @Column(precision = 8, scale = 2)
    private BigDecimal altitude;

    private Double accuracy;

    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt;

    @Column(name = "client_point_id", nullable = false)
    private String clientPointId;
}