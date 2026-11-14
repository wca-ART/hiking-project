package com.hiking.afw.controller;

import com.hiking.afw.security.CurrentUser;
import com.hiking.afw.service.WarningService;
import com.hiking.afw.vo.WarningVO;
import com.hiking.common.ApiResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 出行者接收预警。 */
@RestController
@RequestMapping("/api/v1/app/warnings")
public class WarningController {

    private final WarningService warningService;

    public WarningController(WarningService warningService) {
        this.warningService = warningService;
    }

    @GetMapping
    public ApiResult<List<WarningVO>> list() {
        return ApiResult.ok(warningService.listForUser(CurrentUser.id()));
    }

    @PostMapping("/{id}/ack")
    public ApiResult<Void> ack(@PathVariable Long id) {
        warningService.ack(CurrentUser.id(), id);
        return ApiResult.ok();
    }
}