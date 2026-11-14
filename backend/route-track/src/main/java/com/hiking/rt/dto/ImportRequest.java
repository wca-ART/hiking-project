package com.hiking.rt.dto;

import lombok.Data;

/** 导入请求：content 是 GeoJSON 或 GPX 原文。 */
@Data
public class ImportRequest {

    private String content;
    private Long routeId;
    private String defaultType;
    private String defaultLevel;
    private String name;
    private String difficulty;
    private String description;
}
