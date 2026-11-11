package com.hiking.anomaly.vo;

import lombok.Data;

import java.time.Instant;

@Data
public class AnomalyVO {

    private Long id;
    private Long filingId;
    private Long userId;
    private String type;
    private String severity;
    private String status;
    private String detail;
    private Instant triggeredAt;
    private Instant disposedAt;
    private String disposeNote;
    private Long disposeBy;
}