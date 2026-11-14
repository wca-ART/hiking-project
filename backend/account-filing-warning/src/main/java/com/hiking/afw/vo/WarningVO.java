package com.hiking.afw.vo;

import lombok.Data;

import java.time.Instant;

@Data
public class WarningVO {

    private Long id;
    private String type;
    private String level;
    private String title;
    private String content;
    private String status;
    private Long routeId;
    /** MANUAL / WEATHER */
    private String source;
    /** 更正来源预警 id（R18） */
    private Long correctedFrom;
    private Instant correctedAt;
    private Instant validFrom;
    private Instant validTo;
    private Instant publishedAt;
    /** 当前用户是否已确认阅读（未收到过这条预警时为 null） */
    private Boolean acked;
    /** 已过有效期（App 侧置灰显示） */
    private Boolean expired;
}
