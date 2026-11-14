package com.hiking.rt.repository;

import com.hiking.rt.entity.TrackPoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TrackPointRepository extends JpaRepository<TrackPoint, Long> {

    List<TrackPoint> findByFilingIdOrderBySeqAsc(Long filingId);

    List<TrackPoint> findByFilingIdOrderByCapturedAtAsc(Long filingId);

    boolean existsByFilingIdAndClientPointId(Long filingId, String clientPointId);

    long countByFilingId(Long filingId);

    @Query("select coalesce(max(tp.seq), 0) from TrackPoint tp where tp.filingId = :filingId")
    int maxSeq(@Param("filingId") Long filingId);

    void deleteByFilingId(Long filingId);
}