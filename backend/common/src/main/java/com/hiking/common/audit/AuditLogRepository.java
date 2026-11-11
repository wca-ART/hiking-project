package com.hiking.common.audit;

import org.springframework.data.jpa.repository.JpaRepository;

/** 审计日志仓储（只增不改）。 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}