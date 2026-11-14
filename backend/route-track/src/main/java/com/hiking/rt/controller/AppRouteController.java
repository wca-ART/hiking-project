package com.hiking.rt.controller;

import com.hiking.common.ApiResult;
import com.hiking.rt.service.RiskPointService;
import com.hiking.rt.service.RouteService;
import com.hiking.rt.vo.RiskPointVO;
import com.hiking.rt.vo.RouteVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 出行者侧：路线列表/详情、附近风险点。 */
@RestController
@RequestMapping("/api/v1/app")
public class AppRouteController {

    private final RouteService routeService;
    private final RiskPointService riskPointService;

    public AppRouteController(RouteService routeService, RiskPointService riskPointService) {
        this.routeService = routeService;
        this.riskPointService = riskPointService;
    }

    @GetMapping("/routes")
    public ApiResult<List<RouteVO>> routes() {
        return ApiResult.ok(routeService.listActive());
    }

    @GetMapping("/routes/{id}")
    public ApiResult<RouteService.RouteDetailVO> routeDetail(@PathVariable Long id) {
        return ApiResult.ok(routeService.getDetail(id));
    }

    @GetMapping("/risk-points/nearby")
    public ApiResult<List<RiskPointVO>> nearby(@RequestParam double lng,
                                               @RequestParam double lat,
                                               @RequestParam(required = false) Double radius,
                                               @RequestParam(required = false) Long routeId) {
        return ApiResult.ok(riskPointService.nearby(lng, lat, radius, routeId));
    }
}