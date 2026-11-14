package com.hiking.afw.service;

import com.hiking.afw.dto.FilingCloneRequest;
import com.hiking.afw.dto.FilingCreateRequest;
import com.hiking.afw.dto.FilingUpdateRequest;
import com.hiking.afw.dto.CheckInRequest;
import com.hiking.afw.entity.AppUser;
import com.hiking.afw.entity.CheckIn;
import com.hiking.afw.entity.Companion;
import com.hiking.afw.entity.Filing;
import com.hiking.afw.entity.FilingChangeLog;
import com.hiking.afw.repository.AppUserRepository;
import com.hiking.afw.repository.CheckInRepository;
import com.hiking.afw.repository.CompanionRepository;
import com.hiking.afw.repository.FilingChangeLogRepository;
import com.hiking.afw.repository.FilingRepository;
import com.hiking.afw.repository.FilingSpecifications;
import com.hiking.afw.statemachine.FilingStateMachine;
import com.hiking.afw.vo.CheckInVO;
import com.hiking.afw.vo.ChangeLogVO;
import com.hiking.afw.vo.CompanionVO;
import com.hiking.afw.vo.FilingVO;
import com.hiking.common.BizException;
import com.hiking.common.ErrorCodes;
import com.hiking.common.PageResult;
import com.hiking.common.audit.Auditable;
import jakarta.persistence.EntityManager;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 备案核心业务：创建、提交、修改、取消、结束、复用、打卡、同行人确认。
 * 状态只能通过 FilingStateMachine 改，所有入口都校验「是不是本人 / 是不是同行人」。
 * 每次状态与字段变更都写 filing_change_log（R15），并给相关人发站内通知（R13）。
 */
@Service
public class FilingService {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    private final FilingRepository filings;
    private final CompanionRepository companions;
    private final AppUserRepository users;
    private final CheckInRepository checkIns;
    private final FilingChangeLogRepository changeLogs;
    private final NotificationService notifications;
    private final EntityManager entityManager;

    public FilingService(FilingRepository filings,
                         CompanionRepository companions,
                         AppUserRepository users,
                         CheckInRepository checkIns,
                         FilingChangeLogRepository changeLogs,
                         NotificationService notifications,
                         EntityManager entityManager) {
        this.filings = filings;
        this.companions = companions;
        this.users = users;
        this.checkIns = checkIns;
        this.changeLogs = changeLogs;
        this.notifications = notifications;
        this.entityManager = entityManager;
    }

    // ============================ 写操作 ============================

    @Transactional
    @Auditable(action = "FILING_CREATE", targetType = "FILING")
    public FilingVO create(Long userId, FilingCreateRequest req) {
        validatePlan(req.getPlanStartAt(), req.getPlanEndAt());
        int interval = normalizeInterval(req.getCheckInIntervalMin());

        Filing filing = new Filing();
        filing.setUserId(userId);
        filing.setPlanStartAt(req.getPlanStartAt());
        filing.setPlanEndAt(req.getPlanEndAt());
        filing.setRemark(req.getRemark());
        filing.setCheckInIntervalMin(interval);
        filing.setStatus("DRAFT");

        if (req.getRouteId() != null) {
            filing.setRouteId(req.getRouteId());
        } else if (req.getCustomLine() != null && req.getCustomLine().size() >= 2) {
            filing.setCustomGeom(toLineString(req.getCustomLine()));
        } else {
            throw new BizException(ErrorCodes.BAD_REQUEST, "必须选择预设路线或至少画 2 个点的自定义路线");
        }
        filing = filings.save(filing);
        log(filing.getId(), userId, "CREATE", null, null, null);
        inviteCompanions(userId, filing.getId(), req.getCompanionUsernames());

        if (Boolean.TRUE.equals(req.getSubmit())) {
            return submit(userId, filing.getId());
        }
        return toVO(filing, userId);
    }

    @Transactional
    @Auditable(action = "FILING_SUBMIT", targetType = "FILING")
    public FilingVO submit(Long userId, Long filingId) {
        Filing filing = ownedFiling(userId, filingId);
        String current = filing.getStatus();
        if (!"DRAFT".equals(current) && !"SUBMITTED".equals(current)) {
            throw BizException.conflict("当前状态 " + current + " 不能提交");
        }

        // 未确认的同行人不阻塞提交（R4：未确认不纳入本次备案）
        long pending = companions.countByFilingIdAndStatus(filingId, "PENDING");
        if ("DRAFT".equals(current)) {
            FilingStateMachine.assertTransit(current, "SUBMITTED");
            filing.setStatus("SUBMITTED");
            log(filingId, userId, "SUBMIT", "status", current, "SUBMITTED");
        }

        if (pending == 0) {
            // 无待确认同行人：进入管理员审核，审核通过才生成回执并进入预警推送名单
            FilingStateMachine.assertTransit("SUBMITTED", "AUDITING");
            filing.setStatus("AUDITING");
            filings.save(filing);
            log(filingId, userId, "SUBMIT", "status", "SUBMITTED", "AUDITING");
            notifications.notify(userId, "FILING_STATUS", "备案已提交，等待审核",
                    "备案已提交等待管理员审核，通过后会生成回执编号并开始计时打卡。", "FILING", filingId);
            notifyCompanions(filingId, "同行备案已提交",
                    "领队的备案已提交，时间为 " + filing.getPlanStartAt() + "，等待管理员审核。");
        } else {
            filings.save(filing);
            notifications.notify(userId, "FILING_STATUS", "备案待同行人确认",
                    "还有 " + pending + " 位同行人未确认，全部确认后进入管理员审核。", "FILING", filingId);
        }
        return toVO(filings.save(filing), userId);
    }

    @Transactional
    @Auditable(action = "FILING_UPDATE", targetType = "FILING")
    public FilingVO update(Long userId, Long filingId, FilingUpdateRequest req) {
        Filing filing = ownedFiling(userId, filingId);
        if ("DONE".equals(filing.getStatus()) || "CANCELED".equals(filing.getStatus())) {
            throw BizException.conflict("已结束/已取消的备案不能修改");
        }
        // R15：行中允许改备注/打卡间隔/同行人并留痕，但不允许换路线或改计划时段
        boolean ongoing = "ONGOING".equals(filing.getStatus());
        if (ongoing && ((req.getRouteId() != null && !req.getRouteId().equals(filing.getRouteId()))
                || (req.getCustomLine() != null && !req.getCustomLine().isEmpty())
                || req.getPlanStartAt() != null || req.getPlanEndAt() != null)) {
            throw BizException.conflict("行中不能修改路线或计划时段，只能改备注、打卡间隔与同行人");
        }
        if (req.getPlanStartAt() != null || req.getPlanEndAt() != null) {
            Instant start = req.getPlanStartAt() == null ? filing.getPlanStartAt() : req.getPlanStartAt();
            Instant end = req.getPlanEndAt() == null ? filing.getPlanEndAt() : req.getPlanEndAt();
            validatePlan(start, end);
            if (!start.equals(filing.getPlanStartAt())) {
                log(filingId, userId, "UPDATE", "planStartAt",
                        String.valueOf(filing.getPlanStartAt()), String.valueOf(start));
                filing.setPlanStartAt(start);
            }
            if (!end.equals(filing.getPlanEndAt())) {
                log(filingId, userId, "UPDATE", "planEndAt",
                        String.valueOf(filing.getPlanEndAt()), String.valueOf(end));
                filing.setPlanEndAt(end);
            }
        }
        if (req.getRemark() != null && !req.getRemark().equals(filing.getRemark())) {
            log(filingId, userId, "UPDATE", "remark", filing.getRemark(), req.getRemark());
            filing.setRemark(req.getRemark());
        }
        if (req.getCheckInIntervalMin() != null) {
            int interval = normalizeInterval(req.getCheckInIntervalMin());
            if (!Objects.equals(interval, filing.getCheckInIntervalMin())) {
                log(filingId, userId, "UPDATE", "checkInIntervalMin",
                        String.valueOf(filing.getCheckInIntervalMin()), String.valueOf(interval));
                filing.setCheckInIntervalMin(interval);
            }
        }
        if (req.getRouteId() != null) {
            log(filingId, userId, "UPDATE", "routeId", String.valueOf(filing.getRouteId()),
                    String.valueOf(req.getRouteId()));
            filing.setRouteId(req.getRouteId());
            filing.setCustomGeom(null);
        } else if (req.getCustomLine() != null && req.getCustomLine().size() >= 2) {
            log(filingId, userId, "UPDATE", "customLine", "旧线路", "新线路(" + req.getCustomLine().size() + " 点)");
            filing.setRouteId(null);
            filing.setCustomGeom(toLineString(req.getCustomLine()));
        }
        if (req.getCompanionUsernames() != null) {
            replaceCompanions(userId, filing, req.getCompanionUsernames());
        }
        filing = filings.save(filing);
        notifications.notify(userId, "FILING_STATUS", "备案已修改",
                "备案 " + receiptLabel(filing) + " 的行程信息已更新。", "FILING", filingId);
        notifyCompanions(filingId, "同行备案有变更",
                "领队修改了备案 " + receiptLabel(filing) + " 的行程信息，请查看。");
        return toVO(filing, userId);
    }

    @Transactional
    @Auditable(action = "FILING_CLONE", targetType = "FILING")
    public FilingVO clone(Long userId, Long sourceId, FilingCloneRequest req) {
        Filing source = ownedFiling(userId, sourceId);
        Instant start = req == null || req.getPlanStartAt() == null
                ? source.getPlanStartAt().plus(Duration.ofDays(1))
                : req.getPlanStartAt();
        Instant end = req == null || req.getPlanEndAt() == null
                ? source.getPlanEndAt().plus(Duration.ofDays(1))
                : req.getPlanEndAt();
        validatePlan(start, end);

        Filing filing = new Filing();
        filing.setUserId(userId);
        filing.setRouteId(source.getRouteId());
        filing.setCustomGeom(source.getCustomGeom());
        filing.setPlanStartAt(start);
        filing.setPlanEndAt(end);
        filing.setRemark(source.getRemark());
        filing.setCheckInIntervalMin(source.getCheckInIntervalMin());
        filing.setStatus("DRAFT");
        filing = filings.save(filing);
        log(filing.getId(), userId, "CLONE", "sourceId", String.valueOf(sourceId), String.valueOf(filing.getId()));

        List<String> usernames = new ArrayList<>();
        for (Companion c : companions.findByFilingId(sourceId)) {
            if ("DECLINED".equals(c.getStatus())) {
                continue;
            }
            users.findById(c.getUserId()).ifPresent(u -> usernames.add(u.getUsername()));
        }
        inviteCompanions(userId, filing.getId(), usernames);
        return toVO(filing, userId);
    }

    @Transactional
    @Auditable(action = "FILING_CANCEL", targetType = "FILING")
    public FilingVO cancel(Long userId, Long filingId) {
        Filing filing = ownedFiling(userId, filingId);
        FilingStateMachine.assertTransit(filing.getStatus(), "CANCELED");
        String before = filing.getStatus();
        filing.setStatus("CANCELED");
        filing.setNextCheckInAt(null);
        filings.save(filing);
        log(filingId, userId, "CANCEL", "status", before, "CANCELED");
        notifications.notify(userId, "FILING_STATUS", "备案已取消",
                "备案 " + receiptLabel(filing) + " 已取消，后续不再推送预警。", "FILING", filingId);
        notifyCompanions(filingId, "同行备案已取消", "领队取消了备案 " + receiptLabel(filing) + "。");
        return toVO(filing, userId);
    }

    @Transactional
    @Auditable(action = "FILING_FINISH", targetType = "FILING")
    public FilingVO finish(Long userId, Long filingId) {
        Filing filing = ownedFiling(userId, filingId);
        FilingStateMachine.assertTransit(filing.getStatus(), "DONE");
        filing.setStatus("DONE");
        filing.setNextCheckInAt(null);
        filings.save(filing);
        log(filingId, userId, "FINISH", "status", "ONGOING", "DONE");
        notifications.notify(userId, "FILING_STATUS", "行程已结束",
                "备案 " + receiptLabel(filing) + " 已结束，感谢使用。", "FILING", filingId);
        return toVO(filing, userId);
    }

    /**
     * 打卡：FILED 状态下若已到计划开始时间，顺手切到 ONGOING。
     * 记录时间、坐标、海拔、精度（只增不改），成功后 nextCheckInAt = now + 间隔。
     */
    @Transactional
    @Auditable(action = "FILING_CHECK_IN", targetType = "FILING")
    public CheckInVO checkIn(Long userId, Long filingId, CheckInRequest req) {
        Filing filing = ownedFiling(userId, filingId);
        Instant now = Instant.now();
        if ("FILED".equals(filing.getStatus())) {
            FilingStateMachine.assertTransit("FILED", "ONGOING");
            filing.setStatus("ONGOING");
            log(filingId, userId, "UPDATE", "status", "FILED", "ONGOING");
        } else if (!"ONGOING".equals(filing.getStatus())) {
            throw BizException.conflict("只有行中的备案可以打卡，当前状态 " + filing.getStatus());
        }
        filing.setLastCheckInAt(now);
        filing.setNextCheckInAt(now.plus(Duration.ofMinutes(filing.getCheckInIntervalMin())));
        filings.save(filing);

        CheckIn checkIn = new CheckIn();
        checkIn.setFilingId(filingId);
        checkIn.setUserId(userId);
        if (req != null && req.getLng() != null && req.getLat() != null) {
            checkIn.setLng(req.getLng());
            checkIn.setLat(req.getLat());
        }
        if (req != null) {
            checkIn.setAltitude(req.getAltitude());
            checkIn.setAccuracy(req.getAccuracy());
        }
        CheckInVO vo = CheckInVO.of(checkIns.save(checkIn));
        vo.setNextCheckInAt(filing.getNextCheckInAt());
        return vo;
    }

    @Transactional
    @Auditable(action = "COMPANION_CONFIRM", targetType = "FILING")
    public void confirmCompanion(Long userId, Long filingId, boolean accept) {
        Companion companion = companions.findByFilingIdAndUserId(filingId, userId)
                .orElseThrow(() -> BizException.notFound("没有找到该同行邀请"));
        if (!"PENDING".equals(companion.getStatus())) {
            throw BizException.conflict("该邀请已经处理过了");
        }
        companion.setStatus(accept ? "CONFIRMED" : "DECLINED");
        companion.setConfirmedAt(Instant.now());
        companions.save(companion);

        Filing filing = filings.findById(filingId)
                .orElseThrow(() -> BizException.notFound("备案不存在"));
        if (accept && "SUBMITTED".equals(filing.getStatus())
                && companions.countByFilingIdAndStatus(filingId, "PENDING") == 0) {
            FilingStateMachine.assertTransit("SUBMITTED", "AUDITING");
            filing.setStatus("AUDITING");
            filings.save(filing);
            log(filingId, userId, "COMPANION_CONFIRM", "status", "SUBMITTED", "AUDITING");
            notifications.notify(filing.getUserId(), "FILING_STATUS", "同行人已全部确认",
                    "同行人已全部确认，备案进入管理员审核，通过后会生成回执编号。", "FILING", filingId);
        } else {
            notifications.notify(filing.getUserId(), "FILING_STATUS",
                    accept ? "同行人已确认" : "同行人已拒绝",
                    usernameOf(userId) + (accept ? " 确认参加本次行程。" : " 拒绝了本次邀请。"),
                    "FILING", filingId);
        }
    }

    // ============================ 读操作 ============================

    /** 领队本人或同行人（邀请存在即可）可以看详情；轨迹只给领队看（R4）。 */
    public FilingVO get(Long userId, Long filingId) {
        Filing filing = filings.findById(filingId).orElseThrow(() -> BizException.notFound("备案不存在"));
        boolean owner = filing.getUserId().equals(userId);
        if (!owner && !companions.existsByFilingIdAndUserId(filingId, userId)) {
            throw BizException.forbidden("只能查看自己的备案或受邀同行的备案");
        }
        FilingVO vo = toVO(filing, userId);
        vo.setViewerIsOwner(owner);
        return vo;
    }

    public PageResult<FilingVO> list(Long userId, int page, int size) {
        Page<Filing> result = filings.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(page - 1, size));
        return PageResult.of(result.getTotalElements(), page, size,
                result.getContent().stream().map(f -> toVO(f, userId)).toList());
    }

    /** 管理端用户人员管理：某用户名下报备总数。 */
    public long countByUser(Long userId) {
        return filings.countByUserId(userId);
    }

    /** 同行人待确认的邀请（App 首页红点）。 */
    public List<FilingVO> pendingInvitations(Long userId) {
        List<FilingVO> result = new ArrayList<>();
        for (Companion c : companions.findByUserIdAndStatus(userId, "PENDING")) {
            filings.findById(c.getFilingId()).ifPresent(f -> {
                FilingVO vo = toVO(f, userId);
                vo.setViewerIsOwner(false);
                vo.setCompanionStatus(c.getStatus());
                result.add(vo);
            });
        }
        return result;
    }

    public PageResult<FilingVO> adminSearch(String status, Long routeId, Instant from, Instant to,
                                            String keyword, int page, int size) {
        Page<Filing> result = filings.findAll(
                FilingSpecifications.of(blankToNull(status), routeId, from, to, blankToNull(keyword)),
                PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<FilingVO> list = result.getContent().stream().map(this::toVO).toList();
        return PageResult.of(result.getTotalElements(), page, size, list);
    }

    /** 管理端审核通过：AUDITING → FILED，生成回执编号并进入预警推送名单。 */
    @Transactional
    @Auditable(action = "FILING_APPROVE", targetType = "FILING")
    public FilingVO adminApprove(Long filingId) {
        Filing filing = filings.findById(filingId).orElseThrow(() -> BizException.notFound("备案不存在"));
        String current = filing.getStatus();
        if (!"AUDITING".equals(current) && !"SUBMITTED".equals(current)) {
            throw BizException.conflict("当前状态 " + current + " 不是待审核，只有待审核的备案可以通过");
        }
        FilingStateMachine.assertTransit(current, "FILED");
        filing.setStatus("FILED");
        if (filing.getReceiptNo() == null) {
            filing.setReceiptNo(nextReceiptNo());
        }
        filing.setNextCheckInAt(filing.getPlanStartAt());
        filings.save(filing);
        log(filingId, null, "APPROVE", "status", current, "FILED");
        notifications.notify(filing.getUserId(), "FILING_STATUS", "备案审核通过",
                "备案 " + filing.getReceiptNo() + " 已通过审核，出发后请按间隔打卡。", "FILING", filingId);
        notifyCompanions(filingId, "备案审核通过",
                "领队的备案 " + filing.getReceiptNo() + " 已通过审核。");
        return toVO(filing);
    }

    /** 管理端驳回：AUDITING → DRAFT，用户改完可重新提交。 */
    @Transactional
    @Auditable(action = "FILING_REJECT", targetType = "FILING")
    public FilingVO adminReject(Long filingId, String reason) {
        Filing filing = filings.findById(filingId).orElseThrow(() -> BizException.notFound("备案不存在"));
        String current = filing.getStatus();
        if (!"AUDITING".equals(current)) {
            throw BizException.conflict("只有待审核的备案可以驳回，当前状态 " + current);
        }
        FilingStateMachine.assertTransit("AUDITING", "DRAFT");
        filing.setStatus("DRAFT");
        filings.save(filing);
        String why = (reason == null || reason.isBlank()) ? "资料不完整" : reason.trim();
        log(filingId, null, "REJECT", "status", "AUDITING", "DRAFT");
        notifications.notify(filing.getUserId(), "FILING_STATUS", "备案被驳回",
                "备案未通过审核：" + why + "。请修改后重新提交。", "FILING", filingId);
        return toVO(filing);
    }

    /** 管理端结束行程（人已安全返回/失联处置后归档） */
    @Transactional
    public FilingVO adminFinish(Long filingId) {
        Filing filing = filings.findById(filingId).orElseThrow(() -> BizException.notFound("备案不存在"));
        if (!"ONGOING".equals(filing.getStatus()) && !"FILED".equals(filing.getStatus())) {
            throw BizException.conflict("只有已备案/进行中的行程才能结束");
        }
        String before = filing.getStatus();
        filing.setStatus("DONE");
        filing.setNextCheckInAt(null);
        filings.save(filing);
        log(filingId, null, "FINISH", "status", before, "DONE");
        notifications.notify(filing.getUserId(), "FILING_STATUS", "行程已结束",
                "备案 " + (filing.getReceiptNo() == null ? "#" + filing.getId() : filing.getReceiptNo()) + " 已由管理员归档",
                "FILING", filingId);
        return toVO(filing);
    }

    /** 管理端取消备案（重复报备、测试数据等） */
    public FilingVO adminCancel(Long filingId) {
        Filing filing = filings.findById(filingId).orElseThrow(() -> BizException.notFound("备案不存在"));
        if ("DONE".equals(filing.getStatus()) || "CANCELED".equals(filing.getStatus())) {
            throw BizException.conflict("该备案已结束或已取消");
        }
        String before = filing.getStatus();
        filing.setStatus("CANCELED");
        filing.setNextCheckInAt(null);
        filings.save(filing);
        log(filingId, null, "CANCEL", "status", before, "CANCELED");
        notifications.notify(filing.getUserId(), "FILING_STATUS", "备案已取消",
                "管理员取消了备案 " + (filing.getReceiptNo() == null ? "#" + filing.getId() : filing.getReceiptNo()),
                "FILING", filingId);
        return toVO(filing);
    }

    public FilingVO adminDetail(Long filingId) {
        return toVO(filings.findById(filingId).orElseThrow(() -> BizException.notFound("备案不存在")));
    }

    public List<CheckInVO> checkInList(Long userId, Long filingId, boolean admin) {
        Filing filing = filings.findById(filingId).orElseThrow(() -> BizException.notFound("备案不存在"));
        if (!admin && !filing.getUserId().equals(userId)
                && !companions.existsByFilingIdAndUserId(filingId, userId)) {
            throw BizException.forbidden("只能查看自己参与备案的打卡记录");
        }
        return checkIns.findByFilingIdOrderByCreatedAtAsc(filingId).stream().map(CheckInVO::of).toList();
    }

    public List<ChangeLogVO> changeLogList(Long userId, Long filingId, boolean admin) {
        Filing filing = filings.findById(filingId).orElseThrow(() -> BizException.notFound("备案不存在"));
        if (!admin && !filing.getUserId().equals(userId)) {
            throw BizException.forbidden("只能查看自己备案的变更日志");
        }
        return changeLogs.findByFilingIdOrderByCreatedAtAsc(filingId).stream().map(ChangeLogVO::of).toList();
    }

    // ============================ 内部 ============================

    private void validatePlan(Instant start, Instant end) {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "结束时间必须晚于开始时间");
        }
        if (start.isBefore(Instant.now().minus(Duration.ofDays(1)))) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "开始时间不能早于昨天");
        }
        if (Duration.between(start, end).toMinutes() > 60L * 24 * 30) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "行程不能超过 30 天");
        }
    }

    private int normalizeInterval(Integer raw) {
        int interval = raw == null ? 30 : raw;
        if (interval < 15 || interval > 120) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "打卡间隔必须在 15–120 分钟之间");
        }
        return interval;
    }

    private void inviteCompanions(Long ownerId, Long filingId, List<String> usernames) {
        if (usernames == null || usernames.isEmpty()) {
            return;
        }
        Long owner = ownerId;
        for (String username : usernames) {
            if (username == null || username.isBlank()) {
                continue;
            }
            AppUser companion = users.findByUsername(username.trim())
                    .orElseThrow(() -> new BizException(ErrorCodes.BAD_REQUEST, "同行人不存在：" + username));
            if (companion.getId().equals(owner)) {
                throw new BizException(ErrorCodes.BAD_REQUEST, "不能把自己加为同行人");
            }
            if (companions.findByFilingIdAndUserId(filingId, companion.getId()).isPresent()) {
                continue;
            }
            Companion c = new Companion();
            c.setFilingId(filingId);
            c.setUserId(companion.getId());
            c.setStatus("PENDING");
            companions.save(c);
            notifications.notify(companion.getId(), "FILING_STATUS", "收到同行邀请",
                    usernameOf(owner) + " 邀请你同行，请在「同行确认」里确认或拒绝。", "FILING", filingId);
        }
    }

    private void replaceCompanions(Long ownerId, Filing filing, List<String> usernames) {
        List<String> wanted = new ArrayList<>();
        for (String u : usernames) {
            if (u != null && !u.isBlank()) {
                wanted.add(u.trim());
            }
        }
        for (Companion c : companions.findByFilingId(filing.getId())) {
            String name = usernameOf(c.getUserId());
            if (name == null || !wanted.contains(name)) {
                if ("PENDING".equals(c.getStatus())) {
                    companions.deleteByFilingIdAndUserId(filing.getId(), c.getUserId());
                    log(filing.getId(), ownerId, "UPDATE", "companions", name, "移除");
                }
            }
        }
        inviteCompanions(ownerId, filing.getId(), wanted);
    }

    private Filing ownedFiling(Long userId, Long filingId) {
        Filing filing = filings.findById(filingId)
                .orElseThrow(() -> BizException.notFound("备案不存在"));
        if (!filing.getUserId().equals(userId)) {
            throw BizException.forbidden("只能操作自己的备案");
        }
        return filing;
    }

    /** 唯一回执号：日期前缀 + 全局序列，跨天不会重号。 */
    private String nextReceiptNo() {
        Object value = entityManager
                .createNativeQuery("select nextval('filing_receipt_seq')")
                .getSingleResult();
        long seq = ((Number) value).longValue();
        String date = DateTimeFormatter.ofPattern("yyyyMMdd")
                .withZone(ZoneId.of("Asia/Shanghai")).format(Instant.now());
        return "HB" + date + String.format("%04d", seq);
    }

    private void log(Long filingId, Long userId, String action, String field, String oldValue, String newValue) {
        FilingChangeLog entry = new FilingChangeLog();
        entry.setFilingId(filingId);
        entry.setUserId(userId);
        entry.setAction(action);
        entry.setField(field);
        entry.setOldValue(oldValue);
        entry.setNewValue(newValue);
        changeLogs.save(entry);
    }

    private void notifyCompanions(Long filingId, String title, String content) {
        for (Companion c : companions.findByFilingId(filingId)) {
            if (!"DECLINED".equals(c.getStatus())) {
                notifications.notify(c.getUserId(), "FILING_STATUS", title, content, "FILING", filingId);
            }
        }
    }

    private LineString toLineString(List<List<Double>> line) {
        List<Coordinate> coordinates = new ArrayList<>();
        for (List<Double> pair : line) {
            if (pair == null || pair.size() < 2) {
                continue;
            }
            double lng = pair.get(0);
            double lat = pair.get(1);
            if (lng < 73 || lng > 136 || lat < 3 || lat > 54) {
                throw new BizException(ErrorCodes.BAD_REQUEST, "坐标超出中国范围，请检查经度/纬度是否写反");
            }
            coordinates.add(new Coordinate(lng, lat));
        }
        if (coordinates.size() < 2) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "自定义路线至少需要 2 个点");
        }
        return GEOMETRY_FACTORY.createLineString(coordinates.toArray(new Coordinate[0]));
    }

    private String receiptLabel(Filing filing) {
        return filing.getReceiptNo() == null ? "#" + filing.getId() : filing.getReceiptNo();
    }

    private FilingVO toVO(Filing filing) {
        return toVO(filing, null);
    }

    private FilingVO toVO(Filing filing, Long viewerId) {
        FilingVO vo = new FilingVO();
        vo.setId(filing.getId());
        vo.setUserId(filing.getUserId());
        vo.setOwnerName(usernameOf(filing.getUserId()));
        vo.setRouteId(filing.getRouteId());
        vo.setPlanStartAt(filing.getPlanStartAt());
        vo.setPlanEndAt(filing.getPlanEndAt());
        vo.setStatus(filing.getStatus());
        vo.setReceiptNo(filing.getReceiptNo());
        vo.setRemark(filing.getRemark());
        vo.setCheckInIntervalMin(filing.getCheckInIntervalMin());
        vo.setNextCheckInAt(filing.getNextCheckInAt());
        vo.setLastCheckInAt(filing.getLastCheckInAt());
        vo.setLastLng(filing.getLastLng());
        vo.setLastLat(filing.getLastLat());
        vo.setLastAccuracy(filing.getLastAccuracy());
        vo.setLastReportedAt(filing.getLastReportedAt());
        vo.setCreatedAt(filing.getCreatedAt());
        vo.setUsername(usernameOf(filing.getUserId()));
        vo.setRouteName(routeNameOf(filing.getRouteId()));
        fillOwner(vo, filing.getUserId());
        vo.setCompanions(companionVOs(filing.getId()));
        vo.setCustomLine(toList(filing.getCustomGeom()));
        vo.setViewerIsOwner(viewerId != null && filing.getUserId().equals(viewerId));
        return vo;
    }

    /** 出行人实名与脱敏手机号：管理端列表/详情直接可见，省一次跳转。 */
    private void fillOwner(FilingVO vo, Long userId) {
        AppUser owner = users.findById(userId).orElse(null);
        if (owner == null) {
            return;
        }
        vo.setOwnerRealName(owner.getRealName());
        vo.setOwnerPhoneMasked(AuthService.maskPhone(owner.getPhone()));
    }

    private List<List<Double>> toList(LineString line) {
        if (line == null) {
            return null;
        }
        List<List<Double>> result = new ArrayList<>();
        for (Coordinate c : line.getCoordinates()) {
            result.add(List.of(c.getX(), c.getY()));
        }
        return result;
    }

    private List<CompanionVO> companionVOs(Long filingId) {
        List<CompanionVO> result = new ArrayList<>();
        for (Companion c : companions.findByFilingId(filingId)) {
            CompanionVO vo = new CompanionVO();
            vo.setUserId(c.getUserId());
            vo.setStatus(c.getStatus());
            vo.setConfirmedAt(c.getConfirmedAt());
            AppUser u = users.findById(c.getUserId()).orElse(null);
            if (u != null) {
                vo.setUsername(u.getUsername());
                vo.setRealName(u.getRealName());
            }
            result.add(vo);
        }
        return result;
    }

    private String usernameOf(Long userId) {
        if (userId == null) {
            return null;
        }
        return users.findById(userId).map(AppUser::getUsername).orElse(null);
    }

    /** route 表属于 B 的模块，这里用原生 SQL 取名字，避免跨模块依赖。 */
    private String routeNameOf(Long routeId) {
        if (routeId == null) {
            return null;
        }
        Object value = entityManager
                .createNativeQuery("select name from route where id = ?1")
                .setParameter(1, routeId)
                .getResultList().stream().findFirst().orElse(null);
        return value == null ? null : String.valueOf(value);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    /** 给管理端看：某用户当前进行中的备案（预警与异常引擎复用）。 */
    public Map<Long, Filing> activeFilingsByIds(List<Long> ids) {
        Map<Long, Filing> map = new HashMap<>();
        filings.findAllById(ids).forEach(f -> map.put(f.getId(), f));
        return map;
    }

    /** 异常引擎用：取最后位置（点转成经纬度）。 */
    public static Point pointOf(Filing filing) {
        if (filing.getLastLng() == null || filing.getLastLat() == null) {
            return null;
        }
        return GEOMETRY_FACTORY.createPoint(new Coordinate(filing.getLastLng(), filing.getLastLat()));
    }
}