package com.hiking.afw.controller;

import com.hiking.afw.dto.ChangePasswordRequest;
import com.hiking.afw.dto.LoginRequest;
import com.hiking.afw.dto.PrivacyUpdateRequest;
import com.hiking.afw.dto.RegisterRequest;
import com.hiking.afw.dto.TokenResponse;
import com.hiking.afw.dto.UpdatePhoneRequest;
import com.hiking.afw.dto.UpdateRealNameRequest;
import com.hiking.afw.dto.UpdateUsernameRequest;
import com.hiking.afw.security.CurrentUser;
import com.hiking.afw.service.AuthService;
import com.hiking.afw.vo.MeVO;
import com.hiking.common.ApiResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 出行者账号相关：注册、登录、刷新、我的信息。 */
@RestController
@RequestMapping("/api/v1/app")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/auth/register")
    public ApiResult<TokenResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResult.ok(authService.register(request));
    }

    @PostMapping("/auth/login")
    public ApiResult<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResult.ok(authService.login(request, false));
    }

    @PostMapping("/auth/refresh")
    public ApiResult<TokenResponse> refresh(@RequestParam String refreshToken) {
        return ApiResult.ok(authService.refresh(refreshToken));
    }

    @GetMapping("/me")
    public ApiResult<MeVO> me() {
        return ApiResult.ok(authService.me(CurrentUser.id()));
    }

    @PutMapping("/me")
    public ApiResult<Void> updateMe(@Valid @RequestBody PrivacyUpdateRequest request) {
        authService.updatePrivacy(CurrentUser.id(), request);
        return ApiResult.ok();
    }

    // ---------- 我的设置 ----------

    @PutMapping("/me/password")
    public ApiResult<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(CurrentUser.id(), request.getOldPassword(), request.getNewPassword());
        return ApiResult.ok();
    }

    @PutMapping("/me/username")
    public ApiResult<Void> changeUsername(@Valid @RequestBody UpdateUsernameRequest request) {
        authService.changeUsername(CurrentUser.id(), request.getUsername());
        return ApiResult.ok();
    }

    @PutMapping("/me/phone")
    public ApiResult<Void> changePhone(@Valid @RequestBody UpdatePhoneRequest request) {
        authService.changePhone(CurrentUser.id(), request.getPhone());
        return ApiResult.ok();
    }

    @PutMapping("/me/realname")
    public ApiResult<Void> updateRealName(@Valid @RequestBody UpdateRealNameRequest request) {
        authService.updateRealName(CurrentUser.id(), request.getRealName(), request.getIdCard());
        return ApiResult.ok();
    }

    /** 账号注销：停用账号（备案记录保留供管理端追溯）。 */
    @PostMapping("/me/cancel")
    public ApiResult<Void> cancelAccount() {
        authService.cancelAccount(CurrentUser.id());
        return ApiResult.ok();
    }
}