package com.hiking.afw.vo;

import com.hiking.afw.entity.FilingChangeLog;
import lombok.Data;

import java.time.Instant;

@Data
public class ChangeLogVO {

    private Long id;
    private String action;
    private String field;
    private String oldValue;
    private String newValue;
    private Long userId;
    private Instant createdAt;

    public static ChangeLogVO of(FilingChangeLog log) {
        ChangeLogVO vo = new ChangeLogVO();
        vo.setId(log.getId());
        vo.setAction(log.getAction());
        vo.setField(log.getField());
        vo.setOldValue(log.getOldValue());
        vo.setNewValue(log.getNewValue());
        vo.setUserId(log.getUserId());
        vo.setCreatedAt(log.getCreatedAt());
        return vo;
    }
}
