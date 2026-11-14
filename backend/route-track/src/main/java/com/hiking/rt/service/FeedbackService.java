package com.hiking.rt.service;

import com.hiking.common.BizException;
import com.hiking.common.ErrorCodes;
import com.hiking.common.PageResult;
import com.hiking.rt.dto.FeedbackRequest;
import com.hiking.rt.dto.FeedbackReviewRequest;
import com.hiking.rt.entity.Feedback;
import com.hiking.rt.entity.RiskPoint;
import com.hiking.rt.geo.GeoJson;
import com.hiking.rt.repository.FeedbackRepository;
import com.hiking.rt.repository.RiskPointRepository;
import com.hiking.rt.vo.FeedbackVO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 风险点反馈（R9）与审核（R10）。
 * 出行者上报 → PENDING；管理员通过后生成 source=FEEDBACK 的正式风险点并回填 merged_point_id，
 * 也可以合并到已有风险点（只更新描述与有效期），驳回必须写原因，全程留痕。
 */
@Service
public class FeedbackService {

    private final FeedbackRepository feedbacks;
    private final RiskPointRepository riskPoints;

    public FeedbackService(FeedbackRepository feedbacks, RiskPointRepository riskPoints) {
        this.feedbacks = feedbacks;
        this.riskPoints = riskPoints;
    }

    @Transactional
    public FeedbackVO submit(Long userId, FeedbackRequest req) {
        if (req.getLng() == null || req.getLat() == null) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "请提供风险点位置");
        }
        Feedback feedback = new Feedback();
        feedback.setUserId(userId);
        feedback.setFilingId(req.getFilingId());
        feedback.setType(req.getType() == null ? "OTHER" : req.getType());
        feedback.setGeom(GeoJson.point(req.getLng(), req.getLat()));
        feedback.setContent(req.getContent());
        feedback.setImageUrl(req.getImageUrl());
        feedback.setStatus("PENDING");
        return FeedbackVO.of(feedbacks.save(feedback));
    }

    public List<FeedbackVO> mine(Long userId) {
        return feedbacks.findByUserIdOrderByCreatedAtDesc(userId).stream().map(FeedbackVO::of).toList();
    }

    public PageResult<FeedbackVO> adminList(String status, int page, int size) {
        PageRequest pageable = PageRequest.of(page - 1, size);
        Page<Feedback> result = status == null || status.isBlank()
                ? feedbacks.findAllByOrderByCreatedAtDesc(pageable)
                : feedbacks.findByStatusOrderByCreatedAtDesc(status, pageable);
        return PageResult.of(result.getTotalElements(), page, size,
                result.getContent().stream().map(FeedbackVO::of).toList());
    }

    /**
     * R10 审核：
     * APPROVE → 新建正式风险点；MERGE → 合并到 targetPointId（延长有效期并补充描述）；
     * REJECT → 仅记录原因。三种操作都写 reviewed_by/reviewed_at/review_note。
     */
    @Transactional
    public FeedbackVO review(Long adminId, Long id, FeedbackReviewRequest req) {
        Feedback feedback = feedbacks.findById(id)
                .orElseThrow(() -> BizException.notFound("反馈不存在"));
        if (!"PENDING".equals(feedback.getStatus())) {
            throw BizException.conflict("该反馈已经审核过了");
        }
        String action = req.getAction() == null ? "" : req.getAction().toUpperCase();
        Instant now = Instant.now();
        switch (action) {
            case "APPROVE" -> {
                RiskPoint point = new RiskPoint();
                point.setRouteId(req.getRouteId());
                point.setType(feedback.getType());
                point.setLevel(req.getLevel() == null ? "MEDIUM" : req.getLevel());
                point.setGeom(feedback.getGeom());
                point.setDescription(feedback.getContent());
                point.setImageUrl(feedback.getImageUrl());
                point.setSource("FEEDBACK");
                point.setStatus("ACTIVE");
                point.setValidFrom(now);
                point.setValidTo(now.plus(Duration.ofDays(
                        req.getValidDays() == null ? 30 : req.getValidDays())));
                RiskPoint saved = riskPoints.save(point);
                feedback.setStatus("APPROVED");
                feedback.setMergedPointId(saved.getId());
            }
            case "MERGE" -> {
                if (req.getTargetPointId() == null) {
                    throw new BizException(ErrorCodes.BAD_REQUEST, "合并必须指定目标风险点");
                }
                RiskPoint target = riskPoints.findById(req.getTargetPointId())
                        .orElseThrow(() -> BizException.notFound("目标风险点不存在"));
                if (feedback.getContent() != null && !feedback.getContent().isBlank()) {
                    String merged = target.getDescription() == null || target.getDescription().isBlank()
                            ? feedback.getContent()
                            : target.getDescription() + "；" + feedback.getContent();
                    target.setDescription(merged);
                }
                target.setValidTo(now.plus(Duration.ofDays(
                        req.getValidDays() == null ? 30 : req.getValidDays())));
                riskPoints.save(target);
                feedback.setStatus("MERGED");
                feedback.setMergedPointId(target.getId());
            }
            case "REJECT" -> {
                if (req.getNote() == null || req.getNote().isBlank()) {
                    throw new BizException(ErrorCodes.BAD_REQUEST, "驳回必须填写原因");
                }
                feedback.setStatus("REJECTED");
            }
            default -> throw new BizException(ErrorCodes.BAD_REQUEST, "action 只能是 APPROVE / MERGE / REJECT");
        }
        feedback.setReviewedBy(adminId);
        feedback.setReviewedAt(now);
        feedback.setReviewNote(req.getNote());
        return FeedbackVO.of(feedbacks.save(feedback));
    }

    public List<String> pendingTypes() {
        List<String> types = new ArrayList<>();
        for (Feedback f : feedbacks.findByStatusOrderByCreatedAtDesc("PENDING", PageRequest.of(0, 100)).getContent()) {
            types.add(f.getType());
        }
        return types;
    }
}