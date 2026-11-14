package com.hiking.rt.service;

import com.hiking.common.BizException;
import com.hiking.common.audit.Auditable;
import com.hiking.rt.dto.RouteRequest;
import com.hiking.rt.entity.RouteLine;
import com.hiking.rt.entity.RiskPoint;
import com.hiking.rt.geo.GeoJson;
import com.hiking.rt.repository.RiskPointRepository;
import com.hiking.rt.repository.RouteLineRepository;
import com.hiking.rt.vo.RiskPointVO;
import com.hiking.rt.vo.RouteVO;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Point;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** 路线维护与查询。 */
@Service
public class RouteService {

    private final RouteLineRepository routes;
    private final RiskPointRepository riskPoints;

    public RouteService(RouteLineRepository routes, RiskPointRepository riskPoints) {
        this.routes = routes;
        this.riskPoints = riskPoints;
    }

    public List<RouteVO> listActive() {
        return routes.findByStatusOrderByIdAsc("ACTIVE").stream().map(this::toVO).toList();
    }

    public RouteVO get(Long id) {
        return toVO(routes.findById(id).orElseThrow(() -> BizException.notFound("路线不存在")));
    }

    /** 详情带风险点位，C 端路线详情页一次拿全。 */
    public RouteDetailVO getDetail(Long id) {
        RouteLine route = routes.findById(id).orElseThrow(() -> BizException.notFound("路线不存在"));
        RouteDetailVO detail = new RouteDetailVO();
        detail.setRoute(toVO(route));
        detail.setRiskPoints(riskPoints.findByRouteIdAndStatus(id, "ACTIVE").stream().map(this::toRiskVO).toList());
        return detail;
    }

    public List<RouteVO> listAll() {
        return routes.findAllByOrderByIdAsc().stream().map(this::toVO).toList();
    }

    @Transactional
    @Auditable(action = "ROUTE_CREATE", targetType = "ROUTE")
    public RouteVO create(RouteRequest req) {
        RouteLine route = new RouteLine();
        apply(route, req);
        route.setStatus(req.getStatus() == null ? "ACTIVE" : req.getStatus());
        return toVO(routes.save(route));
    }

    @Transactional
    @Auditable(action = "ROUTE_UPDATE", targetType = "ROUTE")
    public RouteVO update(Long id, RouteRequest req) {
        RouteLine route = routes.findById(id).orElseThrow(() -> BizException.notFound("路线不存在"));
        apply(route, req);
        if (req.getStatus() != null) {
            route.setStatus(req.getStatus());
        }
        return toVO(routes.save(route));
    }

    /** 软删除：置 DISABLED，历史备案仍能查到路线名。 */
    @Transactional
    @Auditable(action = "ROUTE_DELETE", targetType = "ROUTE")
    public void disable(Long id) {
        RouteLine route = routes.findById(id).orElseThrow(() -> BizException.notFound("路线不存在"));
        route.setStatus("DISABLED");
        routes.save(route);
    }

    private void apply(RouteLine route, RouteRequest req) {
        route.setName(req.getName());
        route.setDifficulty(req.getDifficulty());
        route.setDescription(req.getDescription());
        route.setGeom(GeoJson.lineString(req.getLine()));
        double length = GeoJson.lengthMeters(req.getLine());
        route.setDistanceM(BigDecimal.valueOf(length).setScale(2, RoundingMode.HALF_UP));
    }

    private RouteVO toVO(RouteLine route) {
        RouteVO vo = new RouteVO();
        vo.setId(route.getId());
        vo.setName(route.getName());
        vo.setDifficulty(route.getDifficulty());
        vo.setDescription(route.getDescription());
        vo.setDistanceM(route.getDistanceM());
        vo.setStatus(route.getStatus());
        vo.setLine(GeoJson.toPairs(route.getGeom()));
        return vo;
    }

    private RiskPointVO toRiskVO(RiskPoint point) {
        RiskPointVO vo = new RiskPointVO();
        vo.setId(point.getId());
        vo.setRouteId(point.getRouteId());
        vo.setType(point.getType());
        vo.setLevel(point.getLevel());
        Point geom = point.getGeom();
        if (geom != null) {
            vo.setLng(geom.getX());
            vo.setLat(geom.getY());
        }
        vo.setDescription(point.getDescription());
        vo.setImageUrl(point.getImageUrl());
        vo.setSource(point.getSource());
        vo.setStatus(point.getStatus());
        vo.setValidFrom(point.getValidFrom());
        vo.setValidTo(point.getValidTo());
        return vo;
    }

    /** 路线详情组合体（路线 + 风险点）。 */
    public static class RouteDetailVO {
        private RouteVO route;
        private List<RiskPointVO> riskPoints = new ArrayList<>();

        public RouteVO getRoute() {
            return route;
        }

        public void setRoute(RouteVO route) {
            this.route = route;
        }

        public List<RiskPointVO> getRiskPoints() {
            return riskPoints;
        }

        public void setRiskPoints(List<RiskPointVO> riskPoints) {
            this.riskPoints = riskPoints;
        }
    }

    /** 供其他模块按点判断是否在线上（预留）。 */
    public boolean isOnRoute(Coordinate coordinate, RouteLine route, double toleranceMeters) {
        if (route.getGeom() == null || coordinate == null) {
            return false;
        }
        return route.getGeom().distance(GeoJson.point(coordinate.x, coordinate.y)) * 111_320 <= toleranceMeters;
    }
}