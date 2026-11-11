package com.hiking.afw.controller;

import com.hiking.afw.dto.WarningPublishRequest;
import com.hiking.afw.security.CurrentUser;
import com.hiking.afw.service.FilingService;
import com.hiking.afw.service.WarningService;
import com.hiking.afw.vo.FilingVO;
import com.hiking.afw.vo.WarningVO;
import com.hiking.common.ApiResult;
import com.hiking.common.Constants;
import com.hiking.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** 管理端：备案检索 + 预警发布/撤回。 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminFilingController {

    private final FilingService filingService;
    private final WarningService warningService;

    public AdminFilingController(FilingService filingService, WarningService warningService) {
        this.filingService = filingService;
        this.warningService = warningService;
    }

    @GetMapping("/filings")
    public ApiResult<PageResult<FilingVO>> filings(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long routeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResult.ok(filingService.adminSearch(status, routeId, from, to, keyword, page, clampSize(size)));
    }

    @GetMapping("/filings/{id}")
    public ApiResult<FilingVO> filingDetail(@PathVariable Long id) {
        return ApiResult.ok(filingService.adminDetail(id));
    }

    @GetMapping("/warnings")
    public ApiResult<PageResult<WarningVO>> warnings(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResult.ok(warningService.adminList(status, page, clampSize(size)));
    }

    @PostMapping("/warnings")
    public ApiResult<WarningVO> publish(@Valid @RequestBody WarningPublishRequest request) {
        return ApiResult.ok(warningService.publish(CurrentUser.id(), request));
    }

    @PostMapping("/warnings/{id}/retract")
    public ApiResult<WarningVO> retract(@PathVariable Long id) {
        return ApiResult.ok(warningService.retract(id));
    }

    private int clampSize(int size) {
        if (size <= 0) {
            return Constants.PAGE_DEFAULT_SIZE;
        }
        return Math.min(size, Constants.PAGE_MAX_SIZE);
    }
}