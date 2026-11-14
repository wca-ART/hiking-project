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

/** 出行者上报的风险点反馈（R9），审核通过后转成正式 risk_point（R10）。 */
@Entity
@Table(name = "feedback")
@Getter
@Setter
public class Feedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    private Long filingId;

    /** ROCKFALL / LANDSLIDE / FLASH_FLOOD / STEEP / ANIMAL / LOST_SIGNAL / OTHER */
    @Column(nullable = false)
    private String type = "OTHER";

    @Column(columnDefinition = "geometry(Point,4326)", nullable = false)
    private Point geom;

    @Column(length = 512)
    private String content;

    @Column(name = "image_url", length = 512)
    private String imageUrl;

    /** PENDING / APPROVED / REJECTED / MERGED */
    @Column(nullable = false)
    private String status = "PENDING";

    /** 审核通过/合并后生成的正式风险点 id */
    @Column(name = "merged_point_id")
    private Long mergedPointId;

    @Column(name = "review_note", length = 512)
    private String reviewNote;

    private Long reviewedBy;

    private Instant reviewedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;
}
