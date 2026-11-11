package com.hiking.afw.repository;

import com.hiking.afw.entity.WarningHit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WarningHitRepository extends JpaRepository<WarningHit, Long> {

    List<WarningHit> findByUserIdOrderBySentAtDesc(Long userId);

    boolean existsByWarningIdAndUserId(Long warningId, Long userId);
}