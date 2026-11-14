package com.hiking.rt.vo;

import lombok.Data;

import java.time.Instant;

@Data
public class RiskPointVO {

    private Long id;
    private Long routeId;
    private String type;
    private String level;
    private Double lng;
    private Double lat;
    private String description;
    private String imageUrl;
    private String source;
    private String status;
    private Instant validFrom;
    private Instant validTo;
    /** 距离查询点的米数，只有「附近」接口会填 */
    private Double distanceM;
}