package com.hiking.afw.dto;

import jakarta.validation.constraints.Pattern;
import lombok.Data;

/** 修改隐私设置：紧急联系人可改，手机号可见范围可改。 */
@Data
public class PrivacyUpdateRequest {

    private String emergencyContactName;

    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "紧急联系人手机号格式不正确")
    private String emergencyContactPhone;

    /** ADMIN / CONTACT / PUBLIC */
    @Pattern(regexp = "^(ADMIN|CONTACT|PUBLIC)$", message = "隐私范围只能是 ADMIN / CONTACT / PUBLIC")
    private String privacyScope;
}