package com.hiking.anomaly.service;

import com.hiking.anomaly.engine.AnomalyCheck;
import com.hiking.anomaly.entity.AnomalyEvent;
import com.hiking.anomaly.repository.AnomalyEventRepository;
import com.hiking.anomaly.vo.AnomalyVO;
import com.hiking.common.BizException;
import com.hiking.common.PageResult;
import com.hiking.common.audit.Auditable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * 异常事件编排：跑所有 check → 去重落库 → 给管理端查询与处置。
 * 去重靠「同备案同类型只保留一条 OPEN」，与 DB 唯一索引双保险。
 */
@Service
public class AnomalyService {

    private static final Logger log = LoggerFactory.getLogger(AnomalyService.class);

    private final AnomalyEventRepository events;
    private final List<AnomalyCheck> checks;

    public AnomalyService(AnomalyEventRepository events, List<AnomalyCheck> checks) {
        this.events = events;
        this.checks = checks;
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
                event.setStatus("OPEN");
                event.setDetail(d.detail());
                event.setTriggeredAt(Instant.now());
                try {
                    events.save(event);
                    created++;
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

    public PageResult<AnomalyVO> adminList(String status, int page, int size) {
        Page<AnomalyEvent> result = status == null || status.isBlank()
                ? events.findAllByOrderByTriggeredAtDesc(PageRequest.of(page - 1, size))
                : events.findByStatusOrderByTriggeredAtDesc(status, PageRequest.of(page - 1, size));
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
        event.setStatus(close ? "CLOSED" : "ACKED");
        event.setDisposeNote(note);
        event.setDisposeBy(adminId);
        event.setDisposedAt(Instant.now());
        return toVO(events.save(event));
    }

    public long countOpen() {
        return events.countByStatus("OPEN");
    }

    private AnomalyVO toVO(AnomalyEvent event) {
        AnomalyVO vo = new AnomalyVO();
        vo.setId(event.getId());
        vo.setFilingId(event.getFilingId());
        vo.setUserId(event.getUserId());
        vo.setType(event.getType());
        vo.setSeverity(event.getSeverity());
        vo.setStatus(event.getStatus());
        vo.setDetail(event.getDetail());
        vo.setTriggeredAt(event.getTriggeredAt());
        vo.setDisposedAt(event.getDisposedAt());
        vo.setDisposeNote(event.getDisposeNote());
        vo.setDisposeBy(event.getDisposeBy());
        return vo;
    }
}