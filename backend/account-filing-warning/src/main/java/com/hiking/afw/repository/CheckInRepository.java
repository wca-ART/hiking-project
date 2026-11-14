package com.hiking.afw.repository;

import com.hiking.afw.entity.CheckIn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CheckInRepository extends JpaRepository<CheckIn, Long> {

    List<CheckIn> findByFilingIdOrderByCreatedAtAsc(Long filingId);

    Optional<CheckIn> findFirstByFilingIdOrderByCreatedAtDesc(Long filingId);

    long countByFilingId(Long filingId);
}
