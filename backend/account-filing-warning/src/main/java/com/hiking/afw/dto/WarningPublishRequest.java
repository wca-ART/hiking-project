package com.hiking.afw.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.time.Instant;

/** 发布预警。routeId 留空表示影响全域。 */
@Data
public class WarningPublishRequest {

    @NotBlank
    @Pattern(regexp = "^(WEATHER|ROCKFALL|ROAD|OTHER)$", message = "预警类型不合法")
    private String type;

    @NotBlank
    @Pattern(regexp = "^(LOW|MEDIUM|HIGH)$", message = "预警级别不合法")
    private String level;

    @NotBlank
    private String title;

    @NotBlank
    private String content;

    private Long routeId;

    private Instant validFrom;

    private Instant validTo;
}