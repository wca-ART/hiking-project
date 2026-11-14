package com.hiking.afw.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 我的设置 → 账号管理 → 修改用户名。 */
@Data
public class UpdateUsernameRequest {

    @NotBlank
    @Size(min = 4, max = 32)
    private String username;
}