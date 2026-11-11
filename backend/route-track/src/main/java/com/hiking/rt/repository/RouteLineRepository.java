package com.hiking.rt.repository;

import com.hiking.rt.entity.RouteLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RouteLineRepository extends JpaRepository<RouteLine, Long> {

    List<RouteLine> findByStatusOrderByIdAsc(String status);

    List<RouteLine> findAllByOrderByIdAsc();
}