package com.hiking.afw.vo;

import com.hiking.afw.entity.CheckIn;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public class CheckInVO {

    private Long id;
    private Long filingId;
    private Double lng;
    private Double lat;
    private BigDecimal altitude;
    private BigDecimal accuracy;
    private Instant createdAt;
    /** 打完卡后的下次应打卡时间（App 用来重置倒计时） */
    private Instant nextCheckInAt;

    public static CheckInVO of(CheckIn c) {
        CheckInVO vo = new CheckInVO();
        vo.setId(c.getId());
        vo.setFilingId(c.getFilingId());
        vo.setLng(c.getLng());
        vo.setLat(c.getLat());
        vo.setAltitude(c.getAltitude());
        vo.setAccuracy(c.getAccuracy());
        vo.setCreatedAt(c.getCreatedAt());
        return vo;
    }
}
