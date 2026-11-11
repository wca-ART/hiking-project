package com.hiking.rt.controller;

import com.hiking.common.ApiResult;
import com.hiking.rt.dto.RiskPointRequest;
import com.hiking.rt.dto.RouteRequest;
import com.hiking.rt.service.RiskPointService;
import com.hiking.rt.service.RouteService;
import com.hiking.rt.service.TrackService;
import com.hiking.rt.vo.RiskPointVO;
import com.hiking.rt.vo.RouteVO;
import com.hiking.rt.vo.TrackPlaybackVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 管理端：路线与风险点位维护、轨迹回放。 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminGeoController {

    private final RouteService routeService;
    private final RiskPointService riskPointService;
    private final TrackService trackService;

    public AdminGeoController(RouteService routeService,
                              RiskPointService riskPointService,
                              TrackService trackService) {
        this.routeService = routeService;
        this.riskPointService = riskPointService;
        this.trackService = trackService;
    }

    // ---------- 路线 ----------

    @GetMapping("/routes")
    public ApiResult<List<RouteVO>> routes() {
        return ApiResult.ok(routeService.listAll());
    }

    @PostMapping("/routes")
    public ApiResult<RouteVO> createRoute(@Valid @RequestBody RouteRequest request) {
        return ApiResult.ok(routeService.create(request));
    }

    @PutMapping("/routes/{id}")
    public ApiResult<RouteVO> updateRoute(@PathVariable Long id, @Valid @RequestBody RouteRequest request) {
        return ApiResult.ok(routeService.update(id, request));
    }

    @DeleteMapping("/routes/{id}")
    public ApiResult<Void> deleteRoute(@PathVariable Long id) {
        routeService.disable(id);
        return ApiResult.ok();
    }

    // ---------- 风险点位 ----------

    @GetMapping("/risk-points")
    public ApiResult<List<RiskPointVO>> riskPoints(@RequestParam(required = false) Long routeId,
                                                   @RequestParam(required = false) String status) {
        return ApiResult.ok(riskPointService.adminList(routeId, status));
    }

    @PostMapping("/risk-points")
    public ApiResult<RiskPointVO> createRiskPoint(@Valid @RequestBody RiskPointRequest request) {
        return ApiResult.ok(riskPointService.create(request));
    }

    @PutMapping("/risk-points/{id}")
    public ApiResult<RiskPointVO> updateRiskPoint(@PathVariable Long id,
                                                  @Valid @RequestBody RiskPointRequest request) {
        return ApiResult.ok(riskPointService.update(id, request));
    }

    @DeleteMapping("/risk-points/{id}")
    public ApiResult<Void> deleteRiskPoint(@PathVariable Long id) {
        riskPointService.disable(id);
        return ApiResult.ok();
    }

    // ---------- 轨迹回放 ----------

    @GetMapping("/tracks/{filingId}")
    public ApiResult<TrackPlaybackVO> playback(@PathVariable Long filingId,
                                               @RequestParam(required = false) Double tolerance) {
        return ApiResult.ok(trackService.playback(filingId, tolerance));
    }
}