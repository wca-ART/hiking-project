package com.hiking.anomaly.repository;

import com.hiking.anomaly.entity.AnomalyEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnomalyEventRepository extends JpaRepository<AnomalyEvent, Long> {

    boolean existsByFilingIdAndTypeAndStatus(Long filingId, String type, String status);

    Page<AnomalyEvent> findByStatusOrderByTriggeredAtDesc(String status, Pageable pageable);

    Page<AnomalyEvent> findAllByOrderByTriggeredAtDesc(Pageable pageable);

    Page<AnomalyEvent> findByStatus(String status, Pageable pageable);

    long countByStatus(String status);
}