package com.hiking.rt.vo;

import com.hiking.rt.entity.Feedback;
import lombok.Data;

import java.time.Instant;

@Data
public class FeedbackVO {

    private Long id;
    private Long userId;
    private Long filingId;
    private String type;
    private Double lng;
    private Double lat;
    private String content;
    private String imageUrl;
    private String status;
    private Long mergedPointId;
    private String reviewNote;
    private Long reviewedBy;
    private Instant reviewedAt;
    private Instant createdAt;

    public static FeedbackVO of(Feedback f) {
        FeedbackVO vo = new FeedbackVO();
        vo.setId(f.getId());
        vo.setUserId(f.getUserId());
        vo.setFilingId(f.getFilingId());
        vo.setType(f.getType());
        if (f.getGeom() != null) {
            vo.setLng(f.getGeom().getX());
            vo.setLat(f.getGeom().getY());
        }
        vo.setContent(f.getContent());
        vo.setImageUrl(f.getImageUrl());
        vo.setStatus(f.getStatus());
        vo.setMergedPointId(f.getMergedPointId());
        vo.setReviewNote(f.getReviewNote());
        vo.setReviewedBy(f.getReviewedBy());
        vo.setReviewedAt(f.getReviewedAt());
        vo.setCreatedAt(f.getCreatedAt());
        return vo;
    }
}
