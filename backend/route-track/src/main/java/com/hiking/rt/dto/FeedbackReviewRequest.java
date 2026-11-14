package com.hiking.rt.dto;

import lombok.Data;

/** 管理端审核（R10）：APPROVE 新建 / MERGE 合并 / REJECT 驳回。 */
@Data
public class FeedbackReviewRequest {

    private String action;
    private String note;
    private Long routeId;
    private String level;
    private Long validDays;
    private Long targetPointId;
}
