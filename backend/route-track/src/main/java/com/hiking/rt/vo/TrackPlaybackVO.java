package com.hiking.rt.vo;

import lombok.Data;

import java.time.Instant;
import java.util.List;

/** 轨迹回放。line 是抽稀（RDP 5m）后的折线，points 是原始点时间序列。 */
@Data
public class TrackPlaybackVO {

    private Long filingId;
    private List<List<Double>> line;
    private List<PointView> points;
    private Instant startAt;
    private Instant endAt;
    private Integer pointCount;

    @Data
    public static class PointView {
        private Double lng;
        private Double lat;
        private Instant capturedAt;
        private Double accuracy;
    }
}