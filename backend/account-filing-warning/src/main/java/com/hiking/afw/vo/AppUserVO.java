package com.hiking.afw.vo;

import lombok.Data;

import java.time.Instant;

/** 管理端「用户人员管理」列表项：App 注册用户的账号信息概要。 */
@Data
public class AppUserVO {

    private Long id;
    private String username;
    private String nickname;
    private String realName;
    /** 138****8000 */
    private String phoneMasked;
    /** 330***********1234 */
    private String idCardMasked;
    private String role;
    private String privacyScope;
    private Boolean enabled;
    private String emergencyContactName;
    private String emergencyContactPhone;
    private Instant createdAt;
    private Instant lastLoginAt;
    /** 该用户累计报备数 */
    private long filingCount;
}