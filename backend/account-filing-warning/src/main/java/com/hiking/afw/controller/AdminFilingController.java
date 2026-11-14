package com.hiking.afw.controller;

import com.hiking.afw.dto.FilingRejectRequest;
import com.hiking.afw.dto.WarningPublishRequest;
import com.hiking.afw.security.CurrentUser;
import com.hiking.afw.service.FilingService;
import com.hiking.afw.service.WarningService;
import com.hiking.afw.service.WeatherService;
import com.hiking.afw.vo.ChangeLogVO;
import com.hiking.afw.vo.CheckInVO;
import com.hiking.afw.vo.FilingVO;
import com.hiking.afw.vo.WarningStatVO;
import com.hiking.afw.vo.WarningVO;
import com.hiking.common.ApiResult;
import com.hiking.common.BizException;
import com.hiking.common.Constants;
import com.hiking.common.ErrorCodes;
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
import java.util.List;
import java.util.Map;

/** 管理端：备案检索 / 轨迹与打卡查看 / 预警发布、更正、确认、撤回、触达统计 / 天气源。 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminFilingController {

    private final FilingService filingService;
    private final WarningService warningService;
    private final WeatherService weatherService;

    public AdminFilingController(FilingService filingService,
                                 WarningService warningService,
                                 WeatherService weatherService) {
        this.filingService = filingService;
        this.warningService = warningService;
        this.weatherService = weatherService;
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

    /** 管理端审核通过：待审核 → 已备案（生成回执编号，进入推送名单）。 */
    @PostMapping("/filings/{id}/approve")
    public ApiResult<FilingVO> approve(@PathVariable Long id) {
        return ApiResult.ok(filingService.adminApprove(id));
    }

    /** 管理端驳回：待审核 → 草稿，用户修改后可重新提交。 */
    @PostMapping("/filings/{id}/reject")
    public ApiResult<FilingVO> reject(@PathVariable Long id,
                                      @RequestBody(required = false) FilingRejectRequest request) {
        String reason = request == null ? null : request.getReason();
        return ApiResult.ok(filingService.adminReject(id, reason));
    }

    @PostMapping("/filings/{id}/finish")
    public ApiResult<FilingVO> finish(@PathVariable Long id) {
        return ApiResult.ok(filingService.adminFinish(id));
    }

    @PostMapping("/filings/{id}/cancel")
    public ApiResult<FilingVO> cancel(@PathVariable Long id) {
        return ApiResult.ok(filingService.adminCancel(id));
    }

    @GetMapping("/filings/{id}/checkins")
    public ApiResult<List<CheckInVO>> checkIns(@PathVariable Long id) {
        return ApiResult.ok(filingService.checkInList(CurrentUser.id(), id, true));
    }

    @GetMapping("/filings/{id}/changelog")
    public ApiResult<List<ChangeLogVO>> changeLog(@PathVariable Long id) {
        return ApiResult.ok(filingService.changeLogList(CurrentUser.id(), id, true));
    }

    // ---------- 预警 ----------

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

    /** R18 更正：原预警标记 CORRECTED，生成新预警并重新触达。 */
    @PostMapping("/warnings/{id}/correct")
    public ApiResult<WarningVO> correct(@PathVariable Long id,
                                        @Valid @RequestBody WarningPublishRequest request) {
        return ApiResult.ok(warningService.correct(CurrentUser.id(), id, request));
    }

    /** R21 天气源命中的预警由管理员确认后发布。 */
    @PostMapping("/warnings/{id}/confirm")
    public ApiResult<WarningVO> confirm(@PathVariable Long id) {
        return ApiResult.ok(warningService.confirmPending(id));
    }

    /** R20 单条预警触达统计。 */
    @GetMapping("/warnings/{id}/stats")
    public ApiResult<WarningStatVO> stat(@PathVariable Long id) {
        return ApiResult.ok(warningService.stat(id));
    }

    /** R20 区间汇总。 */
    @GetMapping("/warnings/stats")
    public ApiResult<List<WarningStatVO>> stats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return ApiResult.ok(warningService.stats(from, to));
    }

    // ---------- 天气预警源 ----------

    @GetMapping("/weather/pending")
    public ApiResult<List<WarningVO>> pendingWeather() {
        return ApiResult.ok(weatherService.pendingList());
    }

    /** 手工推一包天气报文（无外网时演练 R21）：body 为原始 JSON 字符串。 */
    @PostMapping("/weather/ingest")
    public ApiResult<Map<String, Object>> ingestWeather(@RequestBody com.fasterxml.jackson.databind.JsonNode body) {
        try {
            int created = weatherService.ingest(body.toString());
            return ApiResult.ok(Map.of("created", created));
        } catch (Exception e) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "天气报文解析失败：" + e.getMessage());
        }
    }

    private int clampSize(int size) {
        if (size <= 0) {
            return Constants.PAGE_DEFAULT_SIZE;
        }
        return Math.min(size, Constants.PAGE_MAX_SIZE);
    }
}