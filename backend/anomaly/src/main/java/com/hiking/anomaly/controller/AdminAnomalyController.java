package com.hiking.anomaly.controller;

import com.hiking.afw.security.CurrentUser;
import com.hiking.anomaly.service.AnomalyService;
import com.hiking.anomaly.vo.AnomalyVO;
import com.hiking.common.ApiResult;
import com.hiking.common.Constants;
import com.hiking.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 管理端：异常事件看板与处置。 */
@RestController
@RequestMapping("/api/v1/admin/anomalies")
public class AdminAnomalyController {

    private final AnomalyService anomalyService;

    public AdminAnomalyController(AnomalyService anomalyService) {
        this.anomalyService = anomalyService;
    }

    @GetMapping
    public ApiResult<PageResult<AnomalyVO>> list(@RequestParam(required = false) String status,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return ApiResult.ok(anomalyService.adminList(status, page, Math.min(size, Constants.PAGE_MAX_SIZE)));
    }

    /** R31：单条详情，含最后位置、脱敏联系方式、是否有轨迹可回放。 */
    @GetMapping("/{id}")
    public ApiResult<AnomalyVO> detail(@PathVariable Long id) {
        return ApiResult.ok(anomalyService.detail(id));
    }

    @GetMapping("/summary")
    public ApiResult<Map<String, Object>> summary() {
        return ApiResult.ok(Map.of("open", anomalyService.countOpen()));
    }

    /** body: {"note": "已电话联系本人", "close": true} */
    @PostMapping("/{id}/dispose")
    public ApiResult<AnomalyVO> dispose(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        String note = body == null ? null : String.valueOf(body.getOrDefault("note", ""));
        boolean close = body == null || !Boolean.FALSE.equals(body.get("close"));
        return ApiResult.ok(anomalyService.dispose(CurrentUser.id(), id, note, close));
    }
}