package com.hiking.afw.vo;

import lombok.Data;

/** 预警触达统计（R20）：发送 / 成功 / 确认 / 失败。 */
@Data
public class WarningStatVO {

    private Long warningId;
    private String title;
    private long total;
    private long sent;
    private long acked;
    private long failed;
    private double ackRate;
}
