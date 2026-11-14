package com.hiking.afw.repository;

import com.hiking.afw.entity.EmergencyContact;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EmergencyContactRepository extends JpaRepository<EmergencyContact, Long> {

    List<EmergencyContact> findByUserIdOrderByIdAsc(Long userId);

    void deleteByUserId(Long userId);
}
