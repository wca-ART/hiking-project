package com.hiking.afw.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 注册请求：实名 + 手机号 + 紧急联系人是安全底线，必填。 */
@Data
public class RegisterRequest {

    /** 账号 ID：留空则由系统自动分配（u + 6 位数字） */
    @Size(max = 32)
    private String username;

    @NotBlank
    @Size(min = 8, max = 64)
    private String password;

    @NotBlank
    private String realName;

    /** 昵称，选填（R2） */
    private String nickname;

    /** 身份证号，必填；服务端加密后存 id_card_enc */
    @NotBlank(message = "身份证号必填")
    private String idCard;

    @NotBlank
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    private String emergencyContactName;

    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "紧急联系人手机号格式不正确")
    private String emergencyContactPhone;
}