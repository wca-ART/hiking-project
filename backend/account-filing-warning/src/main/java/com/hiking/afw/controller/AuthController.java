package com.hiking.afw.controller;

import com.hiking.afw.dto.LoginRequest;
import com.hiking.afw.dto.PrivacyUpdateRequest;
import com.hiking.afw.dto.RegisterRequest;
import com.hiking.afw.dto.TokenResponse;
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
}