package com.hiking.afw.dto;

/** 管理端驳回备案：reason 为驳回原因，可为空（为空时用默认文案）。 */
public class FilingRejectRequest {

    private String reason;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}