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
 * 同行人。发起人邀请后对方需确认，全部确认（或没有同行人）才允许进入 FILED。
 */
@Entity
@Table(name = "companion")
@Getter
@Setter
public class Companion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "filing_id", nullable = false)
    private Long filingId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** PENDING / CONFIRMED / DECLINED */
    @Column(nullable = false)
    private String status = "PENDING";

    @Column(name = "invited_at", insertable = false, updatable = false)
    private Instant invitedAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;
}