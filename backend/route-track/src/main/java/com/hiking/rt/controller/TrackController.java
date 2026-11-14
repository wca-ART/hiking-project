package com.hiking.rt.controller;

import com.hiking.afw.security.CurrentUser;
import com.hiking.common.ApiResult;
import com.hiking.rt.dto.TrackBatchRequest;
import com.hiking.rt.dto.TrackBatchResult;
import com.hiking.rt.service.TrackService;
import com.hiking.rt.vo.TrackPlaybackVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 轨迹上报（App 后台定位批量补传）。 */
@RestController
@RequestMapping("/api/v1/app/tracks")
public class TrackController {

    private final TrackService trackService;

    public TrackController(TrackService trackService) {
        this.trackService = trackService;
    }

    /** R25：出行者查看本次轨迹回放（抽稀后）。 */
    @GetMapping("/{filingId}/playback")
    public ApiResult<TrackPlaybackVO> playback(@PathVariable Long filingId,
                                               @RequestParam(required = false) Double tolerance) {
        return ApiResult.ok(trackService.playbackForOwner(CurrentUser.id(), filingId, tolerance));
    }

    @PostMapping("/points")
    public ApiResult<TrackBatchResult> upload(@Valid @RequestBody TrackBatchRequest request) {
        return ApiResult.ok(trackService.ingest(CurrentUser.id(), request));
    }
}