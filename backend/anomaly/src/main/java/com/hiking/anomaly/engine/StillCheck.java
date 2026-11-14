package com.hiking.anomaly.engine;

import com.hiking.afw.entity.Filing;
import com.hiking.afw.repository.FilingRepository;
import com.hiking.common.Constants;
import com.hiking.rt.entity.TrackPoint;
import com.hiking.rt.repository.TrackPointRepository;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 长时间静止：最近 60 分钟内的点，全部落在首点 100 米内。
 * 山地户外「人不动」比「人偏离」更危险（失温、摔伤无法自救）。
 */
@Component
public class StillCheck implements AnomalyCheck {

    private final FilingRepository filings;
    private final TrackPointRepository points;

    public StillCheck(FilingRepository filings, TrackPointRepository points) {
        this.filings = filings;
        this.points = points;
    }

    @Override
    public String type() {
        return "STILL";
    }

    @Override
    public List<Detected> detect() {
        Instant now = Instant.now();
        List<Detected> result = new ArrayList<>();
        for (String status : List.of("ONGOING", "FILED")) {
            for (Filing filing : filings.findByStatus(status)) {
                List<TrackPoint> track = points.findByFilingIdOrderByCapturedAtAsc(filing.getId());
                if (track.size() < 2) {
                    continue;
                }
                TrackPoint first = null;
                TrackPoint last = null;
                boolean still = true;
                for (TrackPoint p : track) {
                    if (p.getCapturedAt().isBefore(now.minus(Duration.ofMinutes(Constants.STILL_MINUTES)))) {
                        continue;
                    }
                    if (first == null) {
                        first = p;
                        last = p;
                        continue;
                    }
                    last = p;
                    double d = distance(first, p);
                    if (d > Constants.STILL_RADIUS_M) {
                        still = false;
                        break;
                    }
                }
                // 必须真的「静止满 60 分钟」：最早与最晚的点跨度不够就不判（R29）
                if (still && first != null && last != null
                        && Duration.between(first.getCapturedAt(), last.getCapturedAt())
                        .compareTo(Duration.ofMinutes(Constants.STILL_MINUTES)) >= 0) {
                    result.add(new Detected(
                            filing.getId(),
                            filing.getUserId(),
                            "MEDIUM",
                            "最近 " + Constants.STILL_MINUTES + " 分钟内位移小于 " + Constants.STILL_RADIUS_M + " 米"));
                }
            }
        }
        return result;
    }

    private double distance(TrackPoint a, TrackPoint b) {
        return com.hiking.rt.geo.GeoJson.distanceMeters(
                a.getGeom().getX(), a.getGeom().getY(),
                b.getGeom().getX(), b.getGeom().getY());
    }
}