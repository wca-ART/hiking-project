package com.hiking.afw.repository;

import com.hiking.afw.entity.Filing;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface FilingRepository extends JpaRepository<Filing, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<Filing> {

    Page<Filing> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    long countByUserId(Long userId);

    List<Filing> findByUserIdAndStatusIn(Long userId, java.util.Collection<String> statuses);

    List<Filing> findByStatus(String status);

    long countByReceiptNoStartingWith(String prefix);

    boolean existsByReceiptNo(String receiptNo);

    List<Filing> findByUserIdAndStatusInOrderByCreatedAtDesc(Long userId, java.util.Collection<String> statuses);

    /** 异常引擎：行中且下次打卡时间已过的备案 */
    List<Filing> findByStatusAndNextCheckInAtBefore(String status, Instant time);

    /** 预警推送：某个路线（或全域）下所有有效备案 */
    @Query("""
            select f from Filing f
            where f.status in ('SUBMITTED','FILED','ONGOING')
              and (:routeId is null or f.routeId = :routeId)
            """)
    List<Filing> findActiveForWarning(@Param("routeId") Long routeId);

}