package com.hiking.rt.service;

import com.hiking.afw.entity.Filing;
import com.hiking.afw.repository.FilingRepository;
import com.hiking.common.BizException;
import com.hiking.common.Constants;
import com.hiking.common.ErrorCodes;
import com.hiking.rt.dto.TrackBatchRequest;
import com.hiking.rt.dto.TrackBatchResult;
import com.hiking.rt.entity.Track;
import com.hiking.rt.entity.TrackPoint;
import com.hiking.rt.geo.GeoJson;
import com.hiking.rt.repository.TrackPointRepository;
import com.hiking.rt.repository.TrackRepository;
import com.hiking.rt.vo.TrackPlaybackVO;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 轨迹采集与回放。
 * 幂等：同一 filingId + clientPointId 只入库一次，App 断网重传不会产生重复点。
 */
@Service
public class TrackService {

    private static final GeometryFactory FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    private final TrackPointRepository points;
    private final TrackRepository tracks;
    private final FilingRepository filings;

    public TrackService(TrackPointRepository points, TrackRepository tracks, FilingRepository filings) {
        this.points = points;
        this.tracks = tracks;
        this.filings = filings;
    }

    @Transactional
    public TrackBatchResult ingest(Long userId, TrackBatchRequest request) {
        Filing filing = filings.findById(request.getFilingId())
                .orElseThrow(() -> BizException.notFound("备案不存在"));
        if (!filing.getUserId().equals(userId)) {
            throw BizException.forbidden("只能给自己的备案上报轨迹");
        }
        if (request.getPoints() == null || request.getPoints().isEmpty()) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "points must not be empty");
        }
        if (!"ONGOING".equals(filing.getStatus()) && !"FILED".equals(filing.getStatus())) {
            throw BizException.conflict("备案当前状态为 " + filing.getStatus() + "，不能记录轨迹");
        }

        int seq = points.maxSeq(request.getFilingId());
        int accepted = 0;
        int duplicated = 0;
        for (TrackBatchRequest.Point p : request.getPoints()) {
            if (points.existsByFilingIdAndClientPointId(request.getFilingId(), p.getClientPointId())) {
                duplicated++;
                continue;
            }
            TrackPoint entity = new TrackPoint();
            entity.setFilingId(request.getFilingId());
            entity.setSeq(++seq);
            entity.setGeom(GeoJson.point(p.getLng(), p.getLat()));
            entity.setAltitude(p.getAltitude());
            entity.setAccuracy(p.getAccuracy());
            entity.setCapturedAt(p.getCapturedAt());
            entity.setClientPointId(p.getClientPointId());
            points.save(entity);
            accepted++;
        }
        rebuildTrack(request.getFilingId());
        updateLastPosition(filing, request.getPoints());
        return new TrackBatchResult(accepted, duplicated);
    }

    /** 回放：默认抽稀 5 米（params.md）。 */
    public TrackPlaybackVO playback(Long filingId, Double toleranceM) {
        double tolerance = toleranceM == null || toleranceM <= 0 ? Constants.TRACK_SIMPLIFY_M : toleranceM;
        List<TrackPoint> raw = points.findByFilingIdOrderByCapturedAtAsc(filingId);
        TrackPlaybackVO vo = new TrackPlaybackVO();
        vo.setFilingId(filingId);
        vo.setPointCount(raw.size());
        if (raw.isEmpty()) {
            vo.setLine(List.of());
            vo.setPoints(List.of());
            return vo;
        }
        vo.setStartAt(raw.get(0).getCapturedAt());
        vo.setEndAt(raw.get(raw.size() - 1).getCapturedAt());

        List<TrackPlaybackVO.PointView> views = new ArrayList<>();
        for (TrackPoint p : raw) {
            TrackPlaybackVO.PointView view = new TrackPlaybackVO.PointView();
            view.setLng(p.getGeom() == null ? null : p.getGeom().getX());
            view.setLat(p.getGeom() == null ? null : p.getGeom().getY());
            view.setCapturedAt(p.getCapturedAt());
            view.setAccuracy(p.getAccuracy());
            views.add(view);
        }
        vo.setPoints(views);

        List<List<Double>> line = new ArrayList<>();
        for (TrackPoint p : raw) {
            if (p.getGeom() != null) {
                line.add(List.of(p.getGeom().getX(), p.getGeom().getY()));
            }
        }
        vo.setLine(simplify(line, tolerance));
        return vo;
    }

    /** R26：把最后一个点的位置/精度写回备案，管理端不查轨迹表就能看到最后位置。 */
    private void updateLastPosition(Filing filing, List<TrackBatchRequest.Point> batch) {
        TrackBatchRequest.Point last = null;
        for (TrackBatchRequest.Point p : batch) {
            if (p.getCapturedAt() == null) {
                last = p;
                continue;
            }
            if (last == null || last.getCapturedAt() == null || p.getCapturedAt().isAfter(last.getCapturedAt())) {
                last = p;
            }
        }
        if (last == null) {
            return;
        }
        filing.setLastLng(last.getLng());
        filing.setLastLat(last.getLat());
        filing.setLastAccuracy(last.getAccuracy());
        filing.setLastReportedAt(last.getCapturedAt() == null ? Instant.now() : last.getCapturedAt());
        filings.save(filing);
    }

    /** App 侧回放（R25）：只有领队本人能看。 */
    public TrackPlaybackVO playbackForOwner(Long userId, Long filingId, Double toleranceM) {
        Filing filing = filings.findById(filingId).orElseThrow(() -> BizException.notFound("备案不存在"));
        if (!filing.getUserId().equals(userId)) {
            throw BizException.forbidden("只有领队可以查看本次轨迹回放");
        }
        return playback(filingId, toleranceM);
    }

    // ============================ 内部 ============================

    private void rebuildTrack(Long filingId) {
        List<TrackPoint> raw = points.findByFilingIdOrderByCapturedAtAsc(filingId);
        Track track = tracks.findByFilingId(filingId).orElseGet(Track::new);
        track.setFilingId(filingId);
        track.setPointCount(raw.size());
        if (!raw.isEmpty()) {
            track.setStartAt(raw.get(0).getCapturedAt());
            track.setEndAt(raw.get(raw.size() - 1).getCapturedAt());
            List<Coordinate> coordinates = new ArrayList<>();
            for (TrackPoint p : raw) {
                if (p.getGeom() != null) {
                    coordinates.add(new Coordinate(p.getGeom().getX(), p.getGeom().getY()));
                }
            }
            track.setGeom(coordinates.size() >= 2
                    ? FACTORY.createLineString(coordinates.toArray(new Coordinate[0]))
                    : null);
        }
        tracks.save(track);
    }

    /**
     * Ramer–Douglas–Peucker 抽稀。距离换算成米（按平均纬度做等距近似），
     * 这样 tolerance=5 就是真的 5 米，而不是 5 度。
     */
    List<List<Double>> simplify(List<List<Double>> line, double toleranceM) {
        if (line.size() < 3) {
            return line;
        }
        double lat0 = 0;
        for (List<Double> p : line) {
            lat0 += p.get(1);
        }
        lat0 /= line.size();
        double mPerDegLat = 110_540d;
        double mPerDegLng = 111_320d * Math.cos(Math.toRadians(lat0));

        List<List<Double>> keep = new ArrayList<>(line.size());
        boolean[] keepFlag = new boolean[line.size()];
        keepFlag[0] = true;
        keepFlag[line.size() - 1] = true;
        rdp(line, 0, line.size() - 1, toleranceM, mPerDegLng, mPerDegLat, keepFlag);
        for (int i = 0; i < line.size(); i++) {
            if (keepFlag[i]) {
                keep.add(line.get(i));
            }
        }
        return keep;
    }

    private void rdp(List<List<Double>> line, int start, int end, double toleranceM,
                     double mPerDegLng, double mPerDegLat, boolean[] keepFlag) {
        if (end <= start + 1) {
            return;
        }
        double maxDist = -1;
        int index = -1;
        for (int i = start + 1; i < end; i++) {
            double d = perpendicularMeters(line.get(i), line.get(start), line.get(end), mPerDegLng, mPerDegLat);
            if (d > maxDist) {
                maxDist = d;
                index = i;
            }
        }
        if (maxDist > toleranceM && index > 0) {
            keepFlag[index] = true;
            rdp(line, start, index, toleranceM, mPerDegLng, mPerDegLat, keepFlag);
            rdp(line, index, end, toleranceM, mPerDegLng, mPerDegLat, keepFlag);
        }
    }

    private double perpendicularMeters(List<Double> p, List<Double> a, List<Double> b,
                                       double mPerDegLng, double mPerDegLat) {
        double px = (p.get(0) - a.get(0)) * mPerDegLng;
        double py = (p.get(1) - a.get(1)) * mPerDegLat;
        double bx = (b.get(0) - a.get(0)) * mPerDegLng;
        double by = (b.get(1) - a.get(1)) * mPerDegLat;
        double len2 = bx * bx + by * by;
        if (len2 == 0) {
            return Math.sqrt(px * px + py * py);
        }
        double t = (px * bx + py * by) / len2;
        t = Math.max(0, Math.min(1, t));
        double dx = px - t * bx;
        double dy = py - t * by;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /** 供异常引擎使用：取某备案最近一个点。 */
    public TrackPoint latestPoint(Long filingId) {
        List<TrackPoint> raw = points.findByFilingIdOrderByCapturedAtAsc(filingId);
        return raw.isEmpty() ? null : raw.get(raw.size() - 1);
    }

    /** 保留给未来：线路是否已有轨迹。 */
    public boolean hasTrack(Long filingId) {
        return points.countByFilingId(filingId) > 0;
    }

    /** 清理某备案的轨迹（测试数据用）。 */
    @Transactional
    public void clear(Long filingId) {
        points.deleteByFilingId(filingId);
        tracks.findByFilingId(filingId).ifPresent(tracks::delete);
    }

    /** 判断 LineString 是否可用（避免空几何入库）。 */
    static boolean usable(LineString line) {
        return line != null && line.getNumPoints() >= 2;
    }
}