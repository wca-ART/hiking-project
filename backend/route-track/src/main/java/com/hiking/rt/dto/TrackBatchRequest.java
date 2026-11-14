package com.hiking.rt.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 批量补传轨迹点。App 攒够 20 个点或满 5 分钟上传一次；
 * clientPointId 是幂等键，重复上传不会产生重复点。
 */
@Data
public class TrackBatchRequest {

    @NotNull
    private Long filingId;

    /** 空数组不在这里拦，交给 service 先判断备案是否存在（不存在的备案要回 404 而不是 400） */
    private List<Point> points;

    @Data
    public static class Point {
        /** App 侧生成的唯一标识（时间戳+随机），用于补传去重 */
        @NotNull
        private String clientPointId;
        @NotNull
        private Double lng;
        @NotNull
        private Double lat;
        private BigDecimal altitude;
        /** 定位精度（米），>100m 的点不参与偏离判定 */
        private Double accuracy;
        @NotNull
        private Instant capturedAt;
    }
}