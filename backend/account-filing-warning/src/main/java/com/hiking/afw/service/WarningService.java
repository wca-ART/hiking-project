package com.hiking.afw.service;

import com.hiking.afw.dto.WarningPublishRequest;
import com.hiking.afw.entity.Filing;
import com.hiking.afw.entity.Warning;
import com.hiking.afw.entity.WarningHit;
import com.hiking.afw.repository.FilingRepository;
import com.hiking.afw.repository.WarningHitRepository;
import com.hiking.afw.repository.WarningRepository;
import com.hiking.afw.vo.WarningVO;
import com.hiking.common.BizException;
import com.hiking.common.PageResult;
import com.hiking.common.audit.Auditable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 预警发布与触达。
 * 发布时按路线（routeId 为空=全域）匹配所有有效备案，为每个用户写一条 warning_hit。
 * 真正的推送通道（个推/厂商通道）留给 App 侧，这里只保证「谁该收到」有据可查。
 */
@Service
public class WarningService {

    private final WarningRepository warnings;
    private final WarningHitRepository hits;
    private final FilingRepository filings;

    public WarningService(WarningRepository warnings,
                          WarningHitRepository hits,
                          FilingRepository filings) {
        this.warnings = warnings;
        this.hits = hits;
        this.filings = filings;
    }

    @Transactional
    @Auditable(action = "WARNING_PUBLISH", targetType = "WARNING")
    public WarningVO publish(Long adminId, WarningPublishRequest req) {
        Warning warning = new Warning();
        warning.setType(req.getType());
        warning.setLevel(req.getLevel());
        warning.setTitle(req.getTitle());
        warning.setContent(req.getContent());
        warning.setRouteId(req.getRouteId());
        warning.setStatus("PUBLISHED");
        warning.setValidFrom(req.getValidFrom() == null ? Instant.now() : req.getValidFrom());
        warning.setValidTo(req.getValidTo() == null ? Instant.now().plus(Duration.ofHours(12)) : req.getValidTo());
        warning.setPublishedAt(Instant.now());
        warning.setCreatedBy(adminId);
        warning = warnings.save(warning);

        List<Filing> targets = filings.findActiveForWarning(req.getRouteId());
        Set<Long> notified = new HashSet<>();
        for (Filing filing : targets) {
            if (!notified.add(filing.getUserId())) {
                continue;
            }
            WarningHit hit = new WarningHit();
            hit.setWarningId(warning.getId());
            hit.setUserId(filing.getUserId());
            hit.setFilingId(filing.getId());
            hit.setStatus("SENT");
            hits.save(hit);
        }
        return toVO(warning, null);
    }

    /** App 侧：本人有效备案对应路线上的预警 + 全域预警。 */
    public List<WarningVO> listForUser(Long userId) {
        Set<Long> routeIds = new LinkedHashSet<>();
        for (Filing filing : filings.findByUserIdAndStatusIn(userId, List.of("SUBMITTED", "FILED", "ONGOING"))) {
            if (filing.getRouteId() != null) {
                routeIds.add(filing.getRouteId());
            }
        }
        List<Warning> result = new ArrayList<>(warnings.findByStatusAndRouteIdIsNullOrderByPublishedAtDesc("PUBLISHED"));
        for (Long routeId : routeIds) {
            result.addAll(warnings.findByStatusAndRouteIdOrderByPublishedAtDesc("PUBLISHED", routeId));
        }
        return result.stream()
                .distinct()
                .map(w -> toVO(w, hits.existsByWarningIdAndUserId(w.getId(), userId)))
                .toList();
    }

    @Transactional
    @Auditable(action = "WARNING_ACK", targetType = "WARNING")
    public void ack(Long userId, Long warningId) {
        WarningHit hit = hits.findByUserIdOrderBySentAtDesc(userId).stream()
                .filter(h -> h.getWarningId().equals(warningId))
                .findFirst()
                .orElseThrow(() -> BizException.notFound("没有收到过这条预警"));
        if ("ACKED".equals(hit.getStatus())) {
            return;
        }
        hit.setStatus("ACKED");
        hit.setAckedAt(Instant.now());
        hits.save(hit);
    }

    @Transactional
    @Auditable(action = "WARNING_RETRACT", targetType = "WARNING")
    public WarningVO retract(Long warningId) {
        Warning warning = warnings.findById(warningId)
                .orElseThrow(() -> BizException.notFound("预警不存在"));
        if (!"PUBLISHED".equals(warning.getStatus())) {
            throw BizException.conflict("只有已发布的预警可以撤回");
        }
        warning.setStatus("RETRACTED");
        return toVO(warnings.save(warning), null);
    }

    public PageResult<WarningVO> adminList(String status, int page, int size) {
        Page<Warning> result = status == null || status.isBlank()
                ? warnings.findAll(PageRequest.of(page - 1, size))
                : warnings.findByStatusOrderByPublishedAtDesc(status, PageRequest.of(page - 1, size));
        return PageResult.of(result.getTotalElements(), page, size,
                result.getContent().stream().map(w -> toVO(w, null)).toList());
    }

    private WarningVO toVO(Warning warning, Boolean acked) {
        WarningVO vo = new WarningVO();
        vo.setId(warning.getId());
        vo.setType(warning.getType());
        vo.setLevel(warning.getLevel());
        vo.setTitle(warning.getTitle());
        vo.setContent(warning.getContent());
        vo.setStatus(warning.getStatus());
        vo.setRouteId(warning.getRouteId());
        vo.setValidFrom(warning.getValidFrom());
        vo.setValidTo(warning.getValidTo());
        vo.setPublishedAt(warning.getPublishedAt());
        vo.setAcked(acked);
        return vo;
    }
}