package com.hiking.afw.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 打卡时附带当次定位（R22）。定位拿不到也允许打卡，坐标留空。 */
@Data
public class CheckInRequest {

    private Double lng;
    private Double lat;
    private BigDecimal altitude;
    private BigDecimal accuracy;
}
