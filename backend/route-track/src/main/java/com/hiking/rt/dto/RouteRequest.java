package com.hiking.rt.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.util.List;

/** 后台维护路线。line 为 [[lng,lat], ...]（WGS-84）。 */
@Data
public class RouteRequest {

    @NotBlank
    private String name;

    @NotBlank
    @Pattern(regexp = "^(EASY|MEDIUM|HARD|EXTREME)$", message = "难度只能是 EASY/MEDIUM/HARD/EXTREME")
    private String difficulty;

    private String description;

    @NotEmpty
    private List<List<Double>> line;

    @Pattern(regexp = "^(ACTIVE|DISABLED)$", message = "状态只能是 ACTIVE 或 DISABLED")
    private String status;
}