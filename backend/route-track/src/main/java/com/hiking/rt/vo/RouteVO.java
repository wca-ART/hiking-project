package com.hiking.rt.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class RouteVO {

    private Long id;
    private String name;
    private String difficulty;
    private String description;
    private BigDecimal distanceM;
    private String status;
    /** [[lng,lat], ...] */
    private List<List<Double>> line;
}