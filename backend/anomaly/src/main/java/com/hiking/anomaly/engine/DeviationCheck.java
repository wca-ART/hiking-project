package com.hiking.anomaly.engine;

import com.hiking.afw.entity.Filing;
import com.hiking.afw.repository.FilingRepository;
import com.hiking.common.Constants;
import com.hiking.rt.entity.RouteLine;
import com.hiking.rt.entity.TrackPoint;
import com.hiking.rt.repository.RouteLineRepository;
import com.hiking.rt.repository.TrackPointRepository;
import org.locationtech.jts.geom.LineString;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 偏离路线：连续 3 个点都离路线 > 200 米。
 * 精度差于 100 米的点直接跳过（山地峡谷里 GPS 漂移很容易几百米），
 * 只用 geometry 距离时单位是度，所以乘 111320 换算成米近似值。
 */
@Component
public class DeviationCheck implements AnomalyCheck {

    private final FilingRepository filings;
    private final TrackPointRepository points;
    private final RouteLineRepository routes;

    public DeviationCheck(FilingRepository filings,
                          TrackPointRepository points,
                          RouteLineRepository routes) {
        this.filings = filings;
        this.points = points;
        this.routes = routes;
    }

    @Override
    public String type() {
        return "DEVIATION";
    }

    @Override
    public List<Detected> detect() {
        List<Detected> result = new ArrayList<>();
        for (String status : List.of("ONGOING", "FILED")) {
            for (Filing filing : filings.findByStatus(status)) {
                LineString planned = plannedLine(filing);
                if (planned == null) {
                    continue;
                }
                List<TrackPoint> track = points.findByFilingIdOrderByCapturedAtAsc(filing.getId());
                // 从最新点往前回溯，收集连续越界的点（跳过精度差的点，抗漂移）
                List<TrackPoint> off = new ArrayList<>();
                for (int i = track.size() - 1; i >= 0; i--) {
                    TrackPoint p = track.get(i);
                    if (p.getGeom() == null) {
                        continue;
                    }
                    if (p.getAccuracy() != null && p.getAccuracy() > Constants.GPS_ACCURACY_BAD_M) {
                        continue;
                    }
                    double meters = planned.distance(p.getGeom()) * 111_320d;
                    if (meters > Constants.DEVIATION_DISTANCE_M) {
                        off.add(0, p);
                    } else {
                        break;
                    }
                }
                // R28：连续 3 个点越界，或持续越界满 10 分钟，任一满足即触发
                if (off.size() >= Constants.DEVIATION_MIN_POINTS) {
                    result.add(new Detected(
                            filing.getId(),
                            filing.getUserId(),
                            "HIGH",
                            "连续 " + off.size() + " 个轨迹点偏离计划路线超过 "
                                    + Constants.DEVIATION_DISTANCE_M + " 米"));
                    continue;
                }
                if (off.size() >= 2) {
                    Duration span = Duration.between(off.get(0).getCapturedAt(),
                            off.get(off.size() - 1).getCapturedAt());
                    if (span.compareTo(Duration.ofMinutes(Constants.DEVIATION_MIN_MINUTES)) >= 0) {
                        result.add(new Detected(
                                filing.getId(),
                                filing.getUserId(),
                                "HIGH",
                                "已持续 " + span.toMinutes() + " 分钟偏离计划路线超过 "
                                        + Constants.DEVIATION_DISTANCE_M + " 米"));
                    }
                }
            }
        }
        return result;
    }

    /** 预设路线优先，自定义路线用备案里画的线。 */
    private LineString plannedLine(Filing filing) {
        if (filing.getRouteId() != null) {
            return routes.findById(filing.getRouteId()).map(RouteLine::getGeom).orElse(null);
        }
        return filing.getCustomGeom();
    }
}