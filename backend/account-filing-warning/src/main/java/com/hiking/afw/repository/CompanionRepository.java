package com.hiking.afw.repository;

import com.hiking.afw.entity.Companion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanionRepository extends JpaRepository<Companion, Long> {

    List<Companion> findByFilingId(Long filingId);

    Optional<Companion> findByFilingIdAndUserId(Long filingId, Long userId);

    long countByFilingIdAndStatusNot(Long filingId, String status);

    List<Companion> findByUserIdAndStatus(Long userId, String status);

    boolean existsByFilingIdAndUserId(Long filingId, Long userId);

    long countByFilingIdAndStatus(Long filingId, String status);

    void deleteByFilingIdAndUserId(Long filingId, Long userId);
}