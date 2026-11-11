package com.hiking.rt.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/** 后台维护风险点位。 */
@Data
public class RiskPointRequest {

    private Long routeId;

    @NotBlank
    @Pattern(regexp = "^(ROCKFALL|LANDSLIDE|FLASH_FLOOD|STEEP|ANIMAL|LOST_SIGNAL|OTHER)$",
            message = "风险类型不合法")
    private String type;

    @NotBlank
    @Pattern(regexp = "^(LOW|MEDIUM|HIGH)$", message = "风险等级不合法")
    private String level;

    @NotNull
    private Double lng;

    @NotNull
    private Double lat;

    private String description;

    private String imageUrl;

    private Instant validFrom;

    private Instant validTo;

    /** 只在更新时使用：ACTIVE / DISABLED */
    @Pattern(regexp = "^(ACTIVE|DISABLED)$", message = "状态只能是 ACTIVE 或 DISABLED")
    private String status;
}