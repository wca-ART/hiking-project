package com.hiking.rt.dto;

import lombok.Data;

/** App 上报风险点（R9）。 */
@Data
public class FeedbackRequest {

    private Long filingId;
    private String type;
    private Double lng;
    private Double lat;
    private String content;
    private String imageUrl;
}
