package com.hiking.afw.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** 备案变更日志（R15）：修改、取消、结束、复用都留一条，可追溯。 */
@Entity
@Table(name = "filing_change_log")
@Getter
@Setter
public class FilingChangeLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "filing_id", nullable = false)
    private Long filingId;

    private Long userId;

    /** CREATE / SUBMIT / UPDATE / CANCEL / FINISH / CLONE */
    @Column(nullable = false)
    private String action;

    private String field;

    @Column(name = "old_value", columnDefinition = "text")
    private String oldValue;

    @Column(name = "new_value", columnDefinition = "text")
    private String newValue;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;
}