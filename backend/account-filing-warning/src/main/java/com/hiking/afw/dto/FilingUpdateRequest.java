package com.hiking.afw.dto;

import lombok.Data;

import java.time.Instant;
import java.util.List;

/** 修改备案（R15）。字段为 null 表示不改；companionUsernames 传了就整体替换邀请名单。 */
@Data
public class FilingUpdateRequest {

    private Long routeId;
    private List<List<Double>> customLine;
    private Instant planStartAt;
    private Instant planEndAt;
    private String remark;
    private Integer checkInIntervalMin;
    private List<String> companionUsernames;
}
