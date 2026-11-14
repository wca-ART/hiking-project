package com.hiking.anomaly.vo;

import lombok.Data;

import java.time.Instant;
import java.util.List;

/** 异常事件（管理端看板）。R30 排序靠 severityRank，R31 免走二次查询就能看到位置与脱敏联系方式。 */
@Data
public class AnomalyVO {

    private Long id;
    private Long filingId;
    private Long userId;
    private String username;
    private String realName;
    /** 138****8000 */
    private String maskedPhone;
    private String routeName;
    private String type;
    private String severity;
    private Short severityRank;
    private String status;
    private String detail;
    private Instant triggeredAt;
    private Instant disposedAt;
    private String disposeNote;
    private Long disposeBy;
    /** 最后上报位置（R31：一键看最后位置） */
    private Double lastLng;
    private Double lastLat;
    private Double lastAccuracy;
    private Instant lastReportedAt;
    /** 脱敏后的紧急联系人：张三 138****8000 */
    private List<String> emergencyContacts;
    /** 该备案有没有轨迹可供回放 */
    private Boolean hasTrack;
}
