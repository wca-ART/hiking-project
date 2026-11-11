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
    private Instant validFrom;
    private Instant validTo;
    private Instant publishedAt;
    /** 当前用户是否已确认阅读 */
    private Boolean acked;
}