package com.hiking.common.audit;

import com.hiking.common.TraceIdHolder;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 审计切面：拦截 {@link Auditable} 注解的方法，成功/失败都落一条 audit_log。
 * 审计写失败绝不影响主流程（吞掉异常，只打日志）。
 */
@Aspect
@Component
public class AuditAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);

    private final AuditLogRepository repository;

    public AuditAspect(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Around("@annotation(auditable)")
    public Object around(ProceedingJoinPoint pjp, Auditable auditable) throws Throwable {
        Object ret;
        try {
            ret = pjp.proceed();
        } catch (Throwable t) {
            record(auditable, "FAIL", t.getMessage());
            throw t;
        }
        record(auditable, "SUCCESS", null);
        return ret;
    }

    private void record(Auditable auditable, String result, String detail) {
        try {
            AuditLog entry = new AuditLog();
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated()) {
                entry.setActorName(auth.getName());
                try {
                    entry.setActorId(Long.valueOf(auth.getName()));
                } catch (NumberFormatException ignored) {
                    // 用户名不是数字（例如 admin），actorId 留空
                }
            }
            entry.setAction(auditable.action());
            entry.setTargetType(auditable.targetType());
            entry.setResult(result);
            if (detail != null) {
                entry.setIp("trace:" + TraceIdHolder.current());
            }
            repository.save(entry);
        } catch (Exception e) {
            log.warn("写审计日志失败 action={} result={}", auditable.action(), result, e);
        }
    }
}