package com.hiking.afw.vo;

import lombok.Data;

import java.time.Instant;
import java.util.List;

/** 备案详情/列表项。前端拿到它就能渲染整张卡片。 */
@Data
public class FilingVO {

    private Long id;
    private Long userId;
    private String username;
    private String ownerName;
    /** 出行人实名（管理端备案列表/详情直接展示） */
    private String ownerRealName;
    /** 出行人手机号，脱敏 138****8000 */
    private String ownerPhoneMasked;
    private Long routeId;
    private String routeName;
    private Instant planStartAt;
    private Instant planEndAt;
    private String status;
    private String receiptNo;
    private String remark;
    private Integer checkInIntervalMin;
    private Instant nextCheckInAt;
    private Instant lastCheckInAt;
    /** 最后一个轨迹点（R26），没有上报过则为 null */
    private Double lastLng;
    private Double lastLat;
    private Double lastAccuracy;
    private Instant lastReportedAt;
    private List<List<Double>> customLine;
    private List<CompanionVO> companions;
    private Instant createdAt;
    /** 当前查看者是不是领队本人（同行人只能看行程，不能看轨迹） */
    private Boolean viewerIsOwner;
    /** 同行人查询里带上自己的确认状态 */
    private String companionStatus;
}
