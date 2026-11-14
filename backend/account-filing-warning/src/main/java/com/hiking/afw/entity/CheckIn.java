package com.hiking.afw.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 打卡记录（R22）。只增不改：没有 update/delete 入口，
 * 时间由数据库默认值 now() 兜底，坐标/海拔/精度取 App 当次定位。
 */
@Entity
@Table(name = "check_in")
@Getter
@Setter
public class CheckIn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "filing_id", nullable = false)
    private Long filingId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    private Double lng;

    private Double lat;

    private BigDecimal altitude;

    private BigDecimal accuracy;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;
}