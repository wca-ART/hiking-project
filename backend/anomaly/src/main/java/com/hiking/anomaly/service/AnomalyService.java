package com.hiking.anomaly.service;

import com.hiking.afw.entity.AppUser;
import com.hiking.afw.entity.EmergencyContact;
import com.hiking.afw.entity.Filing;
import com.hiking.afw.repository.AppUserRepository;
import com.hiking.afw.repository.EmergencyContactRepository;
import com.hiking.afw.repository.FilingRepository;
import com.hiking.afw.service.NotificationService;
import com.hiking.anomaly.engine.AnomalyCheck;
import com.hiking.anomaly.entity.AnomalyEvent;
import com.hiking.anomaly.repository.AnomalyEventRepository;
import com.hiking.anomaly.vo.AnomalyVO;
import com.hiking.common.BizException;
import com.hiking.common.PageResult;
import com.hiking.common.audit.Auditable;
import com.hiking.rt.repository.TrackPointRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 异常事件编排：跑所有 check → 去重落库 → 升级通知 → 管理端查询与处置。
 * 去重靠「同备案同类型只保留一条 OPEN」，与 DB 唯一索引双保险。
 *
 * R27 升级链：MEDIUM（宽限期过）先提醒本人；HIGH（再超 30 分钟）同时提醒紧急联系人与管理端。
 * 站内通知是唯一真实可用的触达通道，所以升级内容会写清「已升级到紧急联系人」，
 * 短信/电话网关不在这套系统里，报告中已注明。
 */
@Service
public class AnomalyService {

    private static final Logger log = LoggerFactory.getLogger(AnomalyService.class);

    private final AnomalyEventRepository events;
    private final List<AnomalyCheck> checks;
    private final FilingRepository filings;
    private final AppUserRepository users;
    private final EmergencyContactRepository contacts;
    private final TrackPointRepository trackPoints;
    private final NotificationService notifications;

    public AnomalyService(AnomalyEventRepository events,
                          List<AnomalyCheck> checks,
                          FilingRepository filings,
                          AppUserRepository users,
                          EmergencyContactRepository contacts,
                          TrackPointRepository trackPoints,
                          NotificationService notifications) {
        this.events = events;
        this.checks = checks;
        this.filings = filings;
        this.users = users;
        this.contacts = contacts;
        this.trackPoints = trackPoints;
        this.notifications = notifications;
    }

    /** 扫一轮，返回新增事件数。任何单个 check 抛异常都不影响其他 check。 */
    @Transactional
    public int scan() {
        int created = 0;
        for (AnomalyCheck check : checks) {
            List<AnomalyCheck.Detected> detected;
            try {
                detected = check.detect();
            } catch (Exception e) {
                log.warn("异常判定 {} 执行失败：{}", check.type(), e.getMessage());
                continue;
            }
            for (AnomalyCheck.Detected d : detected) {
                if (events.existsByFilingIdAndTypeAndStatus(d.filingId(), check.type(), "OPEN")) {
                    continue;
                }
                AnomalyEvent event = new AnomalyEvent();
                event.setFilingId(d.filingId());
                event.setUserId(d.userId());
                event.setType(check.type());
                event.setSeverity(d.severity());
                event.setSeverityRank(rankOf(d.severity()));
                event.setStatus("OPEN");
                event.setDetail(d.detail());
                event.setTriggeredAt(Instant.now());
                try {
                    events.save(event);
                    created++;
                    escalate(event);
                } catch (Exception e) {
                    // 并发下可能撞唯一索引，忽略即可
                    log.debug("异常事件落库冲突，已跳过：{}", e.getMessage());
                }
            }
        }
        if (created > 0) {
            log.info("本轮新增异常事件 {} 条", created);
        }
        return created;
    }

    /** R27：本人必提醒；HIGH 级同时提醒全部管理员与紧急联系人。 */
    private void escalate(AnomalyEvent event) {
        String title = switch (event.getType()) {
            case "TIMEOUT" -> "超时未打卡";
            case "DEVIATION" -> "偏离计划路线";
            case "STILL" -> "长时间静止";
            default -> "安全提醒";
        };
        String content = "【" + event.getSeverity() + "】" + title + "：" + event.getDetail();
        notifications.notify(event.getUserId(), "TIMEOUT", title, content, "FILING", event.getFilingId());
        if (!"HIGH".equals(event.getSeverity())) {
            return;
        }
        String contactSummary = contactSummary(event.getUserId());
        for (AppUser admin : users.findByRole("ADMIN")) {
            notifications.notify(admin.getId(), "EMERGENCY_CONTACT", "【升级】" + title,
                    content + (contactSummary.isEmpty() ? "" : "；紧急联系人：" + contactSummary),
                    "FILING", event.getFilingId());
        }
        notifications.notify(event.getUserId(), "EMERGENCY_CONTACT", "已升级到紧急联系人与管理端",
                title + " 已升级，紧急联系人：" + (contactSummary.isEmpty() ? "未填写" : contactSummary),
                "FILING", event.getFilingId());
    }

    private String contactSummary(Long userId) {
        List<String> parts = new ArrayList<>();
        for (EmergencyContact c : contacts.findByUserIdOrderByIdAsc(userId)) {
            parts.add(c.getName() + " " + maskPhone(c.getPhone()));
        }
        return String.join("，", parts);
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone == null ? "" : phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /** R30：先按严重程度，再按触发时间倒序。 */
    public PageResult<AnomalyVO> adminList(String status, int page, int size) {
        PageRequest pageable = PageRequest.of(page - 1, size, Sort.by(
                Sort.Order.desc("severityRank"), Sort.Order.desc("triggeredAt")));
        Page<AnomalyEvent> result = status == null || status.isBlank()
                ? events.findAll(pageable)
                : events.findByStatus(status, pageable);
        List<AnomalyVO> list = result.getContent().stream().map(this::toVO).toList();
        return PageResult.of(result.getTotalElements(), page, size, list);
    }

    @Transactional
    @Auditable(action = "ANOMALY_DISPOSE", targetType = "ANOMALY")
    public AnomalyVO dispose(Long adminId, Long id, String note, boolean close) {
        AnomalyEvent event = events.findById(id).orElseThrow(() -> BizException.notFound("异常事件不存在"));
        if (!"OPEN".equals(event.getStatus()) && !"ACKED".equals(event.getStatus())) {
            throw BizException.conflict("该事件已处理完成");
        }
        if (close && (note == null || note.isBlank())) {
            throw new BizException(com.hiking.common.ErrorCodes.BAD_REQUEST, "关闭事件必须填写处置备注");
        }
        event.setStatus(close ? "CLOSED" : "ACKED");
        event.setDisposeNote(note);
        event.setDisposeBy(adminId);
        event.setDisposedAt(Instant.now());
        return toVO(events.save(event));
    }

    public long countOpen() {
        return events.countByStatus("OPEN");
    }

    public AnomalyVO detail(Long id) {
        return toVO(events.findById(id).orElseThrow(() -> BizException.notFound("异常事件不存在")));
    }

    private short rankOf(String severity) {
        return switch (severity == null ? "" : severity) {
            case "HIGH" -> 3;
            case "MEDIUM" -> 2;
            case "LOW" -> 1;
            default -> 0;
        };
    }

    private AnomalyVO toVO(AnomalyEvent event) {
        AnomalyVO vo = new AnomalyVO();
        vo.setId(event.getId());
        vo.setFilingId(event.getFilingId());
        vo.setUserId(event.getUserId());
        vo.setType(event.getType());
        vo.setSeverity(event.getSeverity());
        vo.setSeverityRank(event.getSeverityRank());
        vo.setStatus(event.getStatus());
        vo.setDetail(event.getDetail());
        vo.setTriggeredAt(event.getTriggeredAt());
        vo.setDisposedAt(event.getDisposedAt());
        vo.setDisposeNote(event.getDisposeNote());
        vo.setDisposeBy(event.getDisposeBy());

        Filing filing = filings.findById(event.getFilingId()).orElse(null);
        AppUser user = users.findById(event.getUserId()).orElse(null);
        if (user != null) {
            vo.setUsername(user.getUsername());
            vo.setRealName(user.getRealName());
            vo.setMaskedPhone(maskPhone(user.getPhone()));
        }
        if (filing != null) {
            vo.setLastLng(filing.getLastLng());
            vo.setLastLat(filing.getLastLat());
            vo.setLastAccuracy(filing.getLastAccuracy());
            vo.setLastReportedAt(filing.getLastReportedAt());
            vo.setHasTrack(trackPoints.countByFilingId(filing.getId()) > 0);
        }
        List<String> contactList = new ArrayList<>();
        for (EmergencyContact c : contacts.findByUserIdOrderByIdAsc(event.getUserId())) {
            contactList.add(c.getName() + " " + maskPhone(c.getPhone()));
        }
        vo.setEmergencyContacts(contactList);
        return vo;
    }
}