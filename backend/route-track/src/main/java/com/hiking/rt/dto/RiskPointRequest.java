package com.hiking.rt.dto;

import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/** 后台维护风险点位。 */
@Data
public class RiskPointRequest {

    private Long routeId;

    /** 新增必填，更新可只传要改的字段（PATCH 语义的 PUT） */
    @Pattern(regexp = "^(ROCKFALL|LANDSLIDE|FLASH_FLOOD|STEEP|ANIMAL|LOST_SIGNAL|OTHER)$",
            message = "风险类型不合法")
    private String type;

    @Pattern(regexp = "^(LOW|MEDIUM|HIGH)$", message = "风险等级不合法")
    private String level;

    private Double lng;

    private Double lat;

    private String description;

    private String imageUrl;

    private Instant validFrom;

    private Instant validTo;

    /** 只给 validFrom 时，有效天数（默认 30） */
    private Long validDays;

    /** ADMIN / IMPORT / FEEDBACK，更新时可改 */
    @Pattern(regexp = "^(ADMIN|IMPORT|FEEDBACK)$", message = "来源只能是 ADMIN / IMPORT / FEEDBACK")
    private String source;

    /** 只在更新时使用：ACTIVE / DISABLED */
    @Pattern(regexp = "^(ACTIVE|DISABLED)$", message = "状态只能是 ACTIVE 或 DISABLED")
    private String status;
}