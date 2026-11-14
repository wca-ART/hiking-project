package com.hiking.afw.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/** 创建备案。选预设路线传 routeId；自定义路线传 customLine 且 routeId 留空。 */
@Data
public class FilingCreateRequest {

    private Long routeId;

    /** [[lng,lat], ...]，仅自定义路线时使用 */
    private List<List<Double>> customLine;

    @NotNull
    private Instant planStartAt;

    @NotNull
    private Instant planEndAt;

    /** 同行人用户名，邀请后需对方确认 */
    private List<String> companionUsernames;

    private String remark;

    /** 打卡间隔（分钟），15–120，默认 30 */
    private Integer checkInIntervalMin;

    /** true = 创建后立即提交 */
    private Boolean submit;
}