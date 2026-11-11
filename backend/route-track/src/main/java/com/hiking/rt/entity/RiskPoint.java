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

import java.time.Instant;

/** 风险点位。valid_from/valid_to 为空表示长期有效。 */
@Entity
@Table(name = "risk_point")
@Getter
@Setter
public class RiskPoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "route_id")
    private Long routeId;

    /** ROCKFALL / LANDSLIDE / FLASH_FLOOD / STEEP / ANIMAL / LOST_SIGNAL / OTHER */
    @Column(nullable = false)
    private String type;

    /** LOW / MEDIUM / HIGH */
    @Column(nullable = false)
    private String level = "MEDIUM";

    @Column(columnDefinition = "geometry(Point,4326)")
    private Point geom;

    @Column(columnDefinition = "text")
    private String description;

    @Column(name = "image_url")
    private String imageUrl;

    /** ADMIN / IMPORT / FEEDBACK */
    @Column(nullable = false)
    private String source = "ADMIN";

    /** ACTIVE / DISABLED */
    @Column(nullable = false)
    private String status = "ACTIVE";

    @Column(name = "valid_from")
    private Instant validFrom;

    @Column(name = "valid_to")
    private Instant validTo;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;
}