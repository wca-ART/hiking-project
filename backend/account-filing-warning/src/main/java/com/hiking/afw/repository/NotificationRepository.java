package com.hiking.afw.repository;

import com.hiking.afw.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findTop50ByUserIdOrderByCreatedAtDesc(Long userId);

    List<Notification> findTop50ByUserIdAndStatusOrderByCreatedAtDesc(Long userId, String status);

    long countByUserIdAndStatus(Long userId, String status);
}
