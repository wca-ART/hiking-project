package com.hiking.afw.service;

import com.hiking.afw.dto.FilingCreateRequest;
import com.hiking.afw.entity.AppUser;
import com.hiking.afw.entity.Companion;
import com.hiking.afw.entity.Filing;
import com.hiking.afw.repository.AppUserRepository;
import com.hiking.afw.repository.CompanionRepository;
import com.hiking.afw.repository.FilingRepository;
import com.hiking.afw.repository.FilingSpecifications;
import com.hiking.afw.statemachine.FilingStateMachine;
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

/**
 * 备案核心业务：创建、提交、取消、打卡、同行人确认。
 * 状态只能通过 FilingStateMachine 改，所有入口都校验「是不是本人」。
 */
@Service
public class FilingService {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);
    private static final DateTimeFormatter RECEIPT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneId.of("Asia/Shanghai"));

    private final FilingRepository filings;
    private final CompanionRepository companions;
    private final AppUserRepository users;
    private final EntityManager entityManager;

    public FilingService(FilingRepository filings,
                         CompanionRepository companions,
                         AppUserRepository users,
                         EntityManager entityManager) {
        this.filings = filings;
        this.companions = companions;
        this.users = users;
        this.entityManager = entityManager;
    }

    // ============================ 写操作 ============================

    @Transactional
    @Auditable(action = "FILING_CREATE", targetType = "FILING")
    public FilingVO create(Long userId, FilingCreateRequest req) {
        if (req.getPlanEndAt() == null || req.getPlanStartAt() == null || !req.getPlanEndAt().isAfter(req.getPlanStartAt())) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "结束时间必须晚于开始时间");
        }
        if (req.getPlanStartAt().isBefore(Instant.now().minus(Duration.ofDays(1)))) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "开始时间不能早于昨天");
        }
        int interval = req.getCheckInIntervalMin() == null ? 30 : req.getCheckInIntervalMin();
        if (interval < 15 || interval > 120) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "打卡间隔必须在 15–120 分钟之间");
        }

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

        inviteCompanions(userId, filing.getId(), req.getCompanionUsernames());

        if (Boolean.TRUE.equals(req.getSubmit())) {
            return submit(userId, filing.getId());
        }
        return toVO(filing);
    }

    @Transactional
    @Auditable(action = "FILING_SUBMIT", targetType = "FILING")
    public FilingVO submit(Long userId, Long filingId) {
        Filing filing = ownedFiling(userId, filingId);
        String current = filing.getStatus();
        if (!"DRAFT".equals(current) && !"SUBMITTED".equals(current)) {
            throw BizException.conflict("当前状态 " + current + " 不能提交");
        }

        long pending = companions.countByFilingIdAndStatusNot(filingId, "CONFIRMED");
        FilingStateMachine.assertTransit(current, "SUBMITTED");
        if ("DRAFT".equals(current)) {
            filing.setStatus("SUBMITTED");
        }

        if (pending == 0) {
            FilingStateMachine.assertTransit("SUBMITTED", "FILED");
            filing.setStatus("FILED");
            if (filing.getReceiptNo() == null) {
                filing.setReceiptNo(nextReceiptNo());
            }
            filing.setNextCheckInAt(filing.getPlanStartAt());
        }
        return toVO(filings.save(filing));
    }

    @Transactional
    @Auditable(action = "FILING_CANCEL", targetType = "FILING")
    public FilingVO cancel(Long userId, Long filingId) {
        Filing filing = ownedFiling(userId, filingId);
        FilingStateMachine.assertTransit(filing.getStatus(), "CANCELED");
        filing.setStatus("CANCELED");
        filing.setNextCheckInAt(null);
        return toVO(filings.save(filing));
    }

    /**
     * 打卡：FILED 状态下若已到计划开始时间，顺手切到 ONGOING（免去一次手动操作）。
     * 打卡成功后 nextCheckInAt = now + 间隔。
     */
    @Transactional
    @Auditable(action = "FILING_CHECK_IN", targetType = "FILING")
    public Instant checkIn(Long userId, Long filingId) {
        Filing filing = ownedFiling(userId, filingId);
        Instant now = Instant.now();
        if ("FILED".equals(filing.getStatus())) {
            FilingStateMachine.assertTransit("FILED", "ONGOING");
            filing.setStatus("ONGOING");
        } else if (!"ONGOING".equals(filing.getStatus())) {
            throw BizException.conflict("只有行中的备案可以打卡，当前状态 " + filing.getStatus());
        }
        filing.setLastCheckInAt(now);
        filing.setNextCheckInAt(now.plus(Duration.ofMinutes(filing.getCheckInIntervalMin())));
        filings.save(filing);
        return filing.getNextCheckInAt();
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
                && companions.countByFilingIdAndStatusNot(filingId, "CONFIRMED") == 0) {
            FilingStateMachine.assertTransit("SUBMITTED", "FILED");
            filing.setStatus("FILED");
            if (filing.getReceiptNo() == null) {
                filing.setReceiptNo(nextReceiptNo());
            }
            filing.setNextCheckInAt(filing.getPlanStartAt());
            filings.save(filing);
        }
    }

    // ============================ 读操作 ============================

    public FilingVO get(Long userId, Long filingId) {
        return toVO(ownedFiling(userId, filingId));
    }

    public PageResult<FilingVO> list(Long userId, int page, int size) {
        Page<Filing> result = filings.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(page - 1, size));
        return PageResult.of(result.getTotalElements(), page, size, result.getContent().stream().map(this::toVO).toList());
    }

    public PageResult<FilingVO> adminSearch(String status, Long routeId, Instant from, Instant to,
                                            String keyword, int page, int size) {
        Page<Filing> result = filings.findAll(
                FilingSpecifications.of(blankToNull(status), routeId, from, to, blankToNull(keyword)),
                PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<FilingVO> list = result.getContent().stream().map(this::toVO).toList();
        return PageResult.of(result.getTotalElements(), page, size, list);
    }

    public FilingVO adminDetail(Long filingId) {
        return toVO(filings.findById(filingId).orElseThrow(() -> BizException.notFound("备案不存在")));
    }

    // ============================ 内部 ============================

    private void inviteCompanions(Long ownerId, Long filingId, List<String> usernames) {
        if (usernames == null || usernames.isEmpty()) {
            return;
        }
        for (String username : usernames) {
            if (username == null || username.isBlank()) {
                continue;
            }
            AppUser companion = users.findByUsername(username.trim())
                    .orElseThrow(() -> new BizException(ErrorCodes.BAD_REQUEST, "同行人不存在：" + username));
            if (companion.getId().equals(ownerId)) {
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
        }
    }

    private Filing ownedFiling(Long userId, Long filingId) {
        Filing filing = filings.findById(filingId)
                .orElseThrow(() -> BizException.notFound("备案不存在"));
        if (!filing.getUserId().equals(userId)) {
            throw BizException.forbidden("只能操作自己的备案");
        }
        return filing;
    }

    private String nextReceiptNo() {
        String date = RECEIPT_DATE.format(Instant.now());
        String prefix = "HB" + date;
        long todayCount = filings.countByReceiptNoStartingWith(prefix);
        return prefix + String.format("%03d", todayCount + 1);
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

    private FilingVO toVO(Filing filing) {
        FilingVO vo = new FilingVO();
        vo.setId(filing.getId());
        vo.setUserId(filing.getUserId());
        vo.setRouteId(filing.getRouteId());
        vo.setPlanStartAt(filing.getPlanStartAt());
        vo.setPlanEndAt(filing.getPlanEndAt());
        vo.setStatus(filing.getStatus());
        vo.setReceiptNo(filing.getReceiptNo());
        vo.setRemark(filing.getRemark());
        vo.setCheckInIntervalMin(filing.getCheckInIntervalMin());
        vo.setNextCheckInAt(filing.getNextCheckInAt());
        vo.setLastCheckInAt(filing.getLastCheckInAt());
        vo.setCreatedAt(filing.getCreatedAt());
        vo.setUsername(usernameOf(filing.getUserId()));
        vo.setRouteName(routeNameOf(filing.getRouteId()));
        vo.setCompanions(companionVOs(filing.getId()));
        return vo;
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
}