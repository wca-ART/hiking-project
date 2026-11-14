package com.hiking.afw.dto;

import lombok.Data;

import java.time.Instant;

/** 复用历史备案（R12）：路线/自定义线/打卡间隔/同行人照抄，时段可重新指定。 */
@Data
public class FilingCloneRequest {

    private Instant planStartAt;
    private Instant planEndAt;
}
