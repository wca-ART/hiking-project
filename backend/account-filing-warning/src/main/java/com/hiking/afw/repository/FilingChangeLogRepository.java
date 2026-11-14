package com.hiking.afw.repository;

import com.hiking.afw.entity.FilingChangeLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FilingChangeLogRepository extends JpaRepository<FilingChangeLog, Long> {

    List<FilingChangeLog> findByFilingIdOrderByCreatedAtAsc(Long filingId);
}
