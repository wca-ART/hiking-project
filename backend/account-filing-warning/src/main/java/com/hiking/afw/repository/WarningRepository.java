package com.hiking.afw.repository;

import com.hiking.afw.entity.Warning;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WarningRepository extends JpaRepository<Warning, Long> {

    Page<Warning> findByStatusOrderByPublishedAtDesc(String status, Pageable pageable);

    List<Warning> findByStatusAndRouteIdIsNullOrderByPublishedAtDesc(String status);

    List<Warning> findByStatusAndRouteIdOrderByPublishedAtDesc(String status, Long routeId);

    List<Warning> findByStatusOrderByPublishedAtDesc(String status);

    List<Warning> findByStatusOrderByCreatedAtDesc(String status);

    boolean existsByTitleAndStatusIn(String title, java.util.List<String> statuses);
}