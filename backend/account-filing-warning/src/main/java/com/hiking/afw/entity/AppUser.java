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
 * 用户（出行者与管理员共用一张表，用 role 区分）。
 * 身份证号加密存储（idCardEnc），手机号按 privacyScope 脱敏展示。
 */
@Entity
@Table(name = "app_user")
@Getter
@Setter
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    /** USER / ADMIN */
    @Column(nullable = false)
    private String role = "USER";

    @Column(name = "real_name")
    private String realName;

    /** 昵称（选填，展示用） */
    private String nickname;

    @Column(name = "id_card_enc")
    private String idCardEnc;

    private String phone;

    @Column(name = "emergency_contact_name")
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone")
    private String emergencyContactPhone;

    /** ADMIN / CONTACT / PUBLIC */
    /** 初始管理员标记：只有它能创建其他管理员（R3） */
    @Column(name = "super_admin", nullable = false)
    private Boolean superAdmin = Boolean.FALSE;

    @Column(name = "privacy_scope", nullable = false)
    private String privacyScope = "ADMIN";

    @Column(nullable = false)
    private Boolean enabled = Boolean.TRUE;

    @Column(name = "fail_count", nullable = false)
    private Integer failCount = 0;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private Instant updatedAt;
}