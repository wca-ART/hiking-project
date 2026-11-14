package com.hiking.common.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标在需要留痕的服务方法上，例如：
 * <pre>
 * &#64;Auditable(action = "FILING_CANCEL", targetType = "FILING")
 * public void cancel(Long userId, Long filingId) { ... }
 * </pre>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditable {

    /** 动作码，建议 大写_动作，如 FILING_SUBMIT / WARNING_PUBLISH */
    String action();

    /** 目标类型，如 FILING / ROUTE / RISK_POINT / WARNING */
    String targetType() default "";
}