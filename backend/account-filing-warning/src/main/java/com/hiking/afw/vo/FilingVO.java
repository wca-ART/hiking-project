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
    private List<CompanionVO> companions;
    private Instant createdAt;
}