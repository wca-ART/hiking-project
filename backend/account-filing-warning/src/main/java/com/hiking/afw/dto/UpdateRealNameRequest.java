package com.hiking.afw.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 我的设置 → 实名信息管理 → 修改更新实名信息（身份证号服务端加密存储）。 */
@Data
public class UpdateRealNameRequest {

    @NotBlank
    @Size(min = 2, max = 64)
    private String realName;

    /** 18 位（或 15 位旧证）身份证号，选填；传了就整体覆盖 */
    private String idCard;
}