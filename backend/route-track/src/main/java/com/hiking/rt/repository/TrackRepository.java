package com.hiking.rt.repository;

import com.hiking.rt.entity.Track;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TrackRepository extends JpaRepository<Track, Long> {

    Optional<Track> findByFilingId(Long filingId);
}