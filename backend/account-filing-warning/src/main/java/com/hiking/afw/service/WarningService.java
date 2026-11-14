package com.hiking.afw.service;

import com.hiking.afw.dto.WarningPublishRequest;
import com.hiking.afw.entity.Filing;
import com.hiking.afw.entity.Warning;
import com.hiking.afw.entity.WarningHit;
import com.hiking.afw.repository.FilingRepository;
import com.hiking.afw.repository.WarningHitRepository;
import com.hiking.afw.repository.WarningRepository;
import com.hiking.afw.vo.NotificationVO;
import com.hiking.afw.vo.WarningStatVO;
import com.hiking.afw.vo.WarningVO;
import com.hiking.common.BizException;
import com.hiking.common.PageResult;
import com.hiking.common.audit.Auditable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 预警发布、更正、撤回与触达统计。
 * 发布时按路线（routeId 为空=全域）匹配所有有效备案，为每个用户写一条 warning_hit，
 * 同时发一条站内通知（R17）。确认阅读后才算 acked（R20 触达率口径）。
 */
@Service
public class WarningService {

    private final WarningRepository warnings;
    private final WarningHitRepository hits;
    private final FilingRepository filings;
    private final NotificationService notifications;

    public WarningService(WarningRepository warnings,
                          WarningHitRepository hits,
                          FilingRepository filings,
                          NotificationService notifications) {
        this.warnings = warnings;
        this.hits = hits;
        this.filings = filings;
        this.notifications = notifications;
    }

    @Transactional
    @Auditable(action = "WARNING_PUBLISH", targetType = "WARNING")
    public WarningVO publish(Long adminId, WarningPublishRequest req) {
        Warning warning = buildWarning(adminId, req);
        warning.setStatus("PUBLISHED");
        warning.setSource("MANUAL");
        warning = warnings.save(warning);
        deliver(warning, req.getRouteId());
        return toVO(warning, null);
    }

    /** R21：天气源命中的预警先落 PENDING_CONFIRM，管理员确认后才推送。 */
    @Transactional
    public WarningVO createPendingWeather(Long adminId, WarningPublishRequest req) {
        Warning warning = buildWarning(adminId, req);
        warning.setStatus("PENDING_CONFIRM");
        warning.setSource("WEATHER");
        warning = warnings.save(warning);
        return toVO(warning, null);
    }

    @Transactional
    @Auditable(action = "WARNING_CONFIRM", targetType = "WARNING")
    public WarningVO confirmPending(Long warningId) {
        Warning warning = warnings.findById(warningId)
                .orElseThrow(() -> BizException.notFound("预警不存在"));
        if (!"PENDING_CONFIRM".equals(warning.getStatus())) {
            throw BizException.conflict("只有待确认的预警可以确认发布");
        }
        warning.setStatus("PUBLISHED");
        warning.setPublishedAt(Instant.now());
        warnings.save(warning);
        deliver(warning, warning.getRouteId());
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
        Instant now = Instant.now();
        return result.stream()
                .distinct()
                .map(w -> {
                    Boolean acked = hits.findFirstByWarningIdAndUserIdOrderBySentAtDesc(w.getId(), userId)
                            .map(h -> "ACKED".equals(h.getStatus()))
                            .orElse(null);
                    WarningVO vo = toVO(w, acked);
                    vo.setExpired(w.getValidTo() != null && w.getValidTo().isBefore(now));
                    return vo;
                })
                .toList();
    }

    @Transactional
    @Auditable(action = "WARNING_ACK", targetType = "WARNING")
    public void ack(Long userId, Long warningId) {
        WarningHit hit = hits.findFirstByWarningIdAndUserIdOrderBySentAtDesc(warningId, userId)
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
        warnings.save(warning);
        for (WarningHit hit : hits.findByWarningId(warningId)) {
            notifications.notify(hit.getUserId(), "WARNING", "预警已撤回",
                    "「" + warning.getTitle() + "」已由管理员撤回。", "WARNING", warningId);
        }
        return toVO(warning, null);
    }

    /**
     * R18 更正：原预警置 CORRECTED，新建一条 correctedFrom 指向它，并重新触达。
     * 两条记录都留痕，App 侧能看出「这条是更正后的」。
     */
    @Transactional
    @Auditable(action = "WARNING_CORRECT", targetType = "WARNING")
    public WarningVO correct(Long adminId, Long warningId, WarningPublishRequest req) {
        Warning origin = warnings.findById(warningId)
                .orElseThrow(() -> BizException.notFound("预警不存在"));
        if (!"PUBLISHED".equals(origin.getStatus()) && !"CORRECTED".equals(origin.getStatus())) {
            throw BizException.conflict("只有已发布或已更正的预警可以更正");
        }
        origin.setStatus("CORRECTED");
        origin.setCorrectedAt(Instant.now());
        warnings.save(origin);

        Warning warning = buildWarning(adminId, req);
        warning.setStatus("PUBLISHED");
        warning.setSource(origin.getSource());
        warning.setCorrectedFrom(origin.getId());
        warning = warnings.save(warning);
        deliver(warning, req.getRouteId());

        for (WarningHit hit : hits.findByWarningId(origin.getId())) {
            notifications.notify(hit.getUserId(), "WARNING_CORRECT", "预警已更正",
                    "「" + origin.getTitle() + "」已更正为：" + warning.getTitle() + "，请重新阅读。",
                    "WARNING", warning.getId());
        }
        return toVO(warning, null);
    }

    public PageResult<WarningVO> adminList(String status, int page, int size) {
        Page<Warning> result = status == null || status.isBlank()
                ? warnings.findAll(PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "publishedAt")))
                : warnings.findByStatusOrderByPublishedAtDesc(status, PageRequest.of(page - 1, size));
        return PageResult.of(result.getTotalElements(), page, size,
                result.getContent().stream().map(w -> toVO(w, null)).toList());
    }

    /** R20：单条预警的触达统计。 */
    public WarningStatVO stat(Long warningId) {
        Warning warning = warnings.findById(warningId)
                .orElseThrow(() -> BizException.notFound("预警不存在"));
        WarningStatVO vo = new WarningStatVO();
        vo.setWarningId(warningId);
        vo.setTitle(warning.getTitle());
        List<WarningHit> all = hits.findByWarningId(warningId);
        vo.setTotal(all.size());
        vo.setSent(all.size());
        vo.setAcked(all.stream().filter(h -> "ACKED".equals(h.getStatus())).count());
        vo.setFailed(all.stream().filter(h -> "FAILED".equals(h.getStatus())).count());
        vo.setAckRate(all.isEmpty() ? 0d : (double) vo.getAcked() / all.size());
        return vo;
    }

    /** R20：区间内按预警汇总的触达统计。 */
    public List<WarningStatVO> stats(Instant from, Instant to) {
        List<Warning> list = warnings.findByStatusOrderByPublishedAtDesc("PUBLISHED");
        List<WarningStatVO> result = new ArrayList<>();
        for (Warning w : list) {
            if (w.getPublishedAt() == null) {
                continue;
            }
            if (from != null && w.getPublishedAt().isBefore(from)) {
                continue;
            }
            if (to != null && w.getPublishedAt().isAfter(to)) {
                continue;
            }
            result.add(stat(w.getId()));
        }
        return result;
    }

    // ============================ 内部 ============================

    private Warning buildWarning(Long adminId, WarningPublishRequest req) {
        Warning warning = new Warning();
        warning.setType(req.getType());
        warning.setLevel(req.getLevel());
        warning.setTitle(req.getTitle());
        warning.setContent(req.getContent());
        warning.setRouteId(req.getRouteId());
        warning.setValidFrom(req.getValidFrom() == null ? Instant.now() : req.getValidFrom());
        warning.setValidTo(req.getValidTo() == null ? Instant.now().plus(Duration.ofHours(12)) : req.getValidTo());
        warning.setPublishedAt(Instant.now());
        warning.setCreatedBy(adminId);
        return warning;
    }

    private void deliver(Warning warning, Long routeId) {
        List<Filing> targets = filings.findActiveForWarning(routeId);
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
            notifications.notify(filing.getUserId(), "WARNING", "【" + warning.getLevel() + "】" + warning.getTitle(),
                    warning.getContent(), "WARNING", warning.getId());
        }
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
        vo.setSource(warning.getSource());
        vo.setCorrectedFrom(warning.getCorrectedFrom());
        vo.setCorrectedAt(warning.getCorrectedAt());
        vo.setValidFrom(warning.getValidFrom());
        vo.setValidTo(warning.getValidTo());
        vo.setPublishedAt(warning.getPublishedAt());
        vo.setAcked(acked);
        return vo;
    }
}