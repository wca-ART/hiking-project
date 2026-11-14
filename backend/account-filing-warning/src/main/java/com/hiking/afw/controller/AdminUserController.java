package com.hiking.afw.controller;

import com.hiking.afw.dto.CreateAdminRequest;
import com.hiking.afw.security.CurrentUser;
import com.hiking.afw.service.AuthService;
import com.hiking.afw.vo.MeVO;
import com.hiking.common.ApiResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 管理端账号维护（R3）：只有初始管理员能添加其他管理员。 */
@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {

    private final AuthService authService;

    public AdminUserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public ApiResult<List<MeVO>> list() {
        return ApiResult.ok(authService.listAdmins(CurrentUser.id()));
    }

    @PostMapping
    public ApiResult<MeVO> create(@Valid @RequestBody CreateAdminRequest request) {
        return ApiResult.ok(authService.createAdmin(CurrentUser.id(), request));
    }

    /** 撤除副管理员（仅超管）：返回 DELETED（彻底删除）或 DISABLED（有历史引用，改为停用）。 */
    @DeleteMapping("/{id}")
    public ApiResult<String> delete(@PathVariable Long id) {
        return ApiResult.ok(authService.deleteAdmin(CurrentUser.id(), id));
    }
}