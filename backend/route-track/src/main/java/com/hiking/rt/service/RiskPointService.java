package com.hiking.rt.service;

import com.hiking.common.BizException;
import com.hiking.common.Constants;
import com.hiking.common.audit.Auditable;
import com.hiking.rt.dto.RiskPointRequest;
import com.hiking.rt.entity.RiskPoint;
import com.hiking.rt.geo.GeoJson;
import com.hiking.rt.repository.RiskPointRepository;
import com.hiking.rt.vo.RiskPointVO;
import org.locationtech.jts.geom.Point;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 风险点位：后台维护 + 出行者附近查询。 */
@Service
public class RiskPointService {

    private final RiskPointRepository riskPoints;

    public RiskPointService(RiskPointRepository riskPoints) {
        this.riskPoints = riskPoints;
    }

    /**
     * 附近风险点。radius 默认 1000 米，最多返回 50 个。
     * 距离按球面算，返回给前端直接显示「距您 xxx 米」。
     */
    public List<RiskPointVO> nearby(double lng, double lat, Double radiusM, Long routeId) {
        double radius = radiusM == null || radiusM <= 0 ? Constants.NEARBY_DEFAULT_RADIUS_M : radiusM;
        radius = Math.min(radius, 10_000);
        return riskPoints.findNearby(lng, lat, radius, routeId, 50).stream()
                .map(p -> {
                    RiskPointVO vo = toVO(p);
                    if (p.getGeom() != null) {
                        vo.setDistanceM(GeoJson.distanceMeters(lng, lat, p.getGeom().getX(), p.getGeom().getY()));
                    }
                    return vo;
                })
                .toList();
    }

    public List<RiskPointVO> adminList(Long routeId, String status) {
        List<RiskPoint> list = routeId == null
                ? (status == null ? riskPoints.findAll() : riskPoints.findByStatusOrderByIdDesc(status))
                : riskPoints.findByRouteIdAndStatus(routeId, status == null ? "ACTIVE" : status);
        return list.stream().map(this::toVO).toList();
    }

    @Transactional
    @Auditable(action = "RISK_POINT_CREATE", targetType = "RISK_POINT")
    public RiskPointVO create(RiskPointRequest req) {
        RiskPoint point = new RiskPoint();
        apply(point, req);
        point.setSource("ADMIN");
        point.setStatus(req.getStatus() == null ? "ACTIVE" : req.getStatus());
        return toVO(riskPoints.save(point));
    }

    @Transactional
    @Auditable(action = "RISK_POINT_UPDATE", targetType = "RISK_POINT")
    public RiskPointVO update(Long id, RiskPointRequest req) {
        RiskPoint point = riskPoints.findById(id).orElseThrow(() -> BizException.notFound("风险点不存在"));
        apply(point, req);
        if (req.getStatus() != null) {
            point.setStatus(req.getStatus());
        }
        return toVO(riskPoints.save(point));
    }

    @Transactional
    @Auditable(action = "RISK_POINT_DELETE", targetType = "RISK_POINT")
    public void disable(Long id) {
        RiskPoint point = riskPoints.findById(id).orElseThrow(() -> BizException.notFound("风险点不存在"));
        point.setStatus("DISABLED");
        riskPoints.save(point);
    }

    private void apply(RiskPoint point, RiskPointRequest req) {
        point.setRouteId(req.getRouteId());
        point.setType(req.getType());
        point.setLevel(req.getLevel());
        point.setGeom(GeoJson.point(req.getLng(), req.getLat()));
        point.setDescription(req.getDescription());
        point.setImageUrl(req.getImageUrl());
        point.setValidFrom(req.getValidFrom());
        point.setValidTo(req.getValidTo());
    }

    private RiskPointVO toVO(RiskPoint point) {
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
}