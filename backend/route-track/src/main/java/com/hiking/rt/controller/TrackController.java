package com.hiking.rt.controller;

import com.hiking.afw.security.CurrentUser;
import com.hiking.common.ApiResult;
import com.hiking.rt.dto.TrackBatchRequest;
import com.hiking.rt.dto.TrackBatchResult;
import com.hiking.rt.service.TrackService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 轨迹上报（App 后台定位批量补传）。 */
@RestController
@RequestMapping("/api/v1/app/tracks")
public class TrackController {

    private final TrackService trackService;

    public TrackController(TrackService trackService) {
        this.trackService = trackService;
    }

    @PostMapping("/points")
    public ApiResult<TrackBatchResult> upload(@Valid @RequestBody TrackBatchRequest request) {
        return ApiResult.ok(trackService.ingest(CurrentUser.id(), request));
    }
}