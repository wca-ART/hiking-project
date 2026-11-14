package com.hiking.afw.vo;

import lombok.Data;

import java.time.Instant;

@Data
public class CompanionVO {

    private Long userId;
    private String username;
    private String realName;
    private String status;
    private Instant confirmedAt;
}