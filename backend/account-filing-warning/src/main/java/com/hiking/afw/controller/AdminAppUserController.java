package com.hiking.afw.controller;

import com.hiking.afw.security.CurrentUser;
import com.hiking.afw.service.AuthService;
import com.hiking.afw.service.FilingService;
import com.hiking.afw.vo.AppUserDetailVO;
import com.hiking.afw.vo.AppUserVO;
import com.hiking.afw.vo.FilingVO;
import com.hiking.common.ApiResult;
import com.hiking.common.Constants;
import com.hiking.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端「用户人员管理」：App 注册用户（role=USER）的账号信息与全部报备。
 * 与 /admin/users（管理员账号维护，R3）刻意分开，避免两种角色混在一张表里。
 */
@RestController
@RequestMapping("/api/v1/admin/app-users")
public class AdminAppUserController {

    private final AuthService authService;
    private final FilingService filingService;

    public AdminAppUserController(AuthService authService, FilingService filingService) {
        this.authService = authService;
        this.filingService = filingService;
    }

    @GetMapping
    public ApiResult<PageResult<AppUserVO>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageResult<AppUserVO> result = authService.searchAppUsers(keyword, page, clampSize(size));
        for (AppUserVO vo : result.getList()) {
            vo.setFilingCount(filingService.countByUser(vo.getId()));
        }
        return ApiResult.ok(result);
    }

    /** 账号详情 + 该用户最近 100 条报备。敏感字段（完整手机号 / 身份证号 / 紧急联系人电话）仅超管可见。 */
    @GetMapping("/{id}")
    public ApiResult<AppUserDetailVO> detail(@PathVariable Long id) {
        AppUserDetailVO vo = authService.appUser(id, authService.isSuperAdmin(CurrentUser.id()));
        PageResult<FilingVO> filings = filingService.list(id, 1, Constants.PAGE_MAX_SIZE);
        vo.setFilings(filings.getList());
        vo.setFilingTotal(filings.getTotal());
        vo.setFilingCount(filings.getTotal());
        return ApiResult.ok(vo);
    }

    private int clampSize(int size) {
        if (size <= 0) {
            return Constants.PAGE_DEFAULT_SIZE;
        }
        return Math.min(size, Constants.PAGE_MAX_SIZE);
    }
}