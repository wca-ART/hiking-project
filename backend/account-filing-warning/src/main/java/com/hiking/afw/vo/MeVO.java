package com.hiking.afw.vo;

import lombok.Data;

/** 我的信息。手机号按隐私范围脱敏，永远不返回完整号码。 */
@Data
public class MeVO {

    private Long userId;
    private String username;
    private String realName;
    /** 形如 138****8000 */
    private String phoneMasked;
    private String privacyScope;
    private String emergencyContactName;
    private String emergencyContactPhone;
}