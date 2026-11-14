package com.hiking.afw.controller;

import com.hiking.afw.dto.CheckInRequest;
import com.hiking.afw.dto.FilingCloneRequest;
import com.hiking.afw.dto.FilingCreateRequest;
import com.hiking.afw.dto.FilingUpdateRequest;
import com.hiking.afw.security.CurrentUser;
import com.hiking.afw.service.FilingService;
import com.hiking.afw.vo.CheckInVO;
import com.hiking.afw.vo.ChangeLogVO;
import com.hiking.afw.vo.FilingVO;
import com.hiking.common.ApiResult;
import com.hiking.common.Constants;
import com.hiking.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 出行者备案：创建、修改、提交、取消、结束、复用、打卡、同行人确认、查询。 */
@RestController
@RequestMapping("/api/v1/app/filings")
public class FilingController {

    private final FilingService filingService;

    public FilingController(FilingService filingService) {
        this.filingService = filingService;
    }

    @PostMapping
    public ApiResult<FilingVO> create(@Valid @RequestBody FilingCreateRequest request) {
        return ApiResult.ok(filingService.create(CurrentUser.id(), request));
    }

    @GetMapping
    public ApiResult<PageResult<FilingVO>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResult.ok(filingService.list(CurrentUser.id(), page, clampSize(size)));
    }

    /** 我收到的同行邀请（待确认）。 */
    @GetMapping("/invitations")
    public ApiResult<List<FilingVO>> invitations() {
        return ApiResult.ok(filingService.pendingInvitations(CurrentUser.id()));
    }

    @GetMapping("/{id}")
    public ApiResult<FilingVO> detail(@PathVariable Long id) {
        return ApiResult.ok(filingService.get(CurrentUser.id(), id));
    }

    @PutMapping("/{id}")
    public ApiResult<FilingVO> update(@PathVariable Long id, @RequestBody FilingUpdateRequest request) {
        return ApiResult.ok(filingService.update(CurrentUser.id(), id, request));
    }

    @PostMapping("/{id}/submit")
    public ApiResult<FilingVO> submit(@PathVariable Long id) {
        return ApiResult.ok(filingService.submit(CurrentUser.id(), id));
    }

    @PostMapping("/{id}/cancel")
    public ApiResult<FilingVO> cancel(@PathVariable Long id) {
        return ApiResult.ok(filingService.cancel(CurrentUser.id(), id));
    }

    /** 结束行程（R14：ONGOING → DONE）。 */
    @PostMapping("/{id}/finish")
    public ApiResult<FilingVO> finish(@PathVariable Long id) {
        return ApiResult.ok(filingService.finish(CurrentUser.id(), id));
    }

    /** 复用历史备案生成新的草稿（R12）。 */
    @PostMapping("/{id}/clone")
    public ApiResult<FilingVO> clone(@PathVariable Long id,
                                     @RequestBody(required = false) FilingCloneRequest request) {
        return ApiResult.ok(filingService.clone(CurrentUser.id(), id, request));
    }

    /** 打卡：时间由服务端记，坐标/海拔/精度取 App 当次定位。 */
    @PostMapping("/{id}/checkin")
    public ApiResult<Map<String, Object>> checkIn(@PathVariable Long id,
                                                  @RequestBody(required = false) CheckInRequest request) {
        CheckInVO checkIn = filingService.checkIn(CurrentUser.id(), id, request);
        return ApiResult.ok(Map.of(
                "nextCheckInAt", checkIn.getNextCheckInAt(),
                "checkIn", checkIn));
    }

    @GetMapping("/{id}/checkins")
    public ApiResult<List<CheckInVO>> checkIns(@PathVariable Long id) {
        return ApiResult.ok(filingService.checkInList(CurrentUser.id(), id, false));
    }

    @GetMapping("/{id}/changelog")
    public ApiResult<List<ChangeLogVO>> changeLog(@PathVariable Long id) {
        return ApiResult.ok(filingService.changeLogList(CurrentUser.id(), id, false));
    }

    @PostMapping("/{id}/companions/confirm")
    public ApiResult<Void> confirmCompanion(@PathVariable Long id,
                                            @RequestBody Map<String, Boolean> body) {
        boolean accept = body == null || !Boolean.FALSE.equals(body.get("accept"));
        filingService.confirmCompanion(CurrentUser.id(), id, accept);
        return ApiResult.ok();
    }

    private int clampSize(int size) {
        if (size <= 0) {
            return Constants.PAGE_DEFAULT_SIZE;
        }
        return Math.min(size, Constants.PAGE_MAX_SIZE);
    }
}