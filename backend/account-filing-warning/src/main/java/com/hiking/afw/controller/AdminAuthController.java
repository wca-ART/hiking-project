package com.hiking.afw.controller;

import com.hiking.afw.dto.ChangePasswordRequest;
import com.hiking.afw.dto.LoginRequest;
import com.hiking.afw.dto.TokenResponse;
import com.hiking.afw.security.CurrentUser;
import com.hiking.afw.service.AuthService;
import com.hiking.common.ApiResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 管理端登录与改密。 */
@RestController
@RequestMapping("/api/v1/admin/auth")
public class AdminAuthController {

    private final AuthService authService;

    public AdminAuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResult<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResult.ok(authService.login(request, true));
    }

    @PutMapping("/password")
    public ApiResult<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(CurrentUser.id(), request.getOldPassword(), request.getNewPassword());
        return ApiResult.ok();
    }
}