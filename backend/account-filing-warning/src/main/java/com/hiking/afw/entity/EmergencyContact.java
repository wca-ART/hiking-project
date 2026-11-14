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

/** 紧急联系人（R2 支持多人，按创建顺序展示）。 */
@Entity
@Table(name = "emergency_contact")
@Getter
@Setter
public class EmergencyContact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String phone;

    /** 关系：父母 / 配偶 / 朋友 等，选填 */
    private String relation;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;
}