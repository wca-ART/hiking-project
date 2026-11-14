package com.hiking.afw.vo;

import com.hiking.afw.entity.Notification;
import lombok.Data;

import java.time.Instant;

@Data
public class NotificationVO {

    private Long id;
    private String type;
    private String title;
    private String content;
    private String refType;
    private Long refId;
    private String status;
    private Instant createdAt;
    private Instant readAt;

    public static NotificationVO of(Notification n) {
        NotificationVO vo = new NotificationVO();
        vo.setId(n.getId());
        vo.setType(n.getType());
        vo.setTitle(n.getTitle());
        vo.setContent(n.getContent());
        vo.setRefType(n.getRefType());
        vo.setRefId(n.getRefId());
        vo.setStatus(n.getStatus());
        vo.setCreatedAt(n.getCreatedAt());
        vo.setReadAt(n.getReadAt());
        return vo;
    }
}
