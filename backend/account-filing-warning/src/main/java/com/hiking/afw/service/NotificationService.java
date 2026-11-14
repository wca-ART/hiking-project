package com.hiking.afw.service;

import com.hiking.afw.entity.Notification;
import com.hiking.afw.repository.NotificationRepository;
import com.hiking.afw.vo.NotificationVO;
import com.hiking.common.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * 站内通知。所有业务动作（备案状态变化、预警发布/更正、超时升级、反馈审核）
 * 都从这里发一条，App 端轮询 /app/notifications 展示。
 * 短信/厂商推送需要第三方资质，暂未接入；这里保证「该通知谁」有据可查。
 */
@Service
public class NotificationService {

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional
    public void notify(Long userId, String type, String title, String content, String refType, Long refId) {
        if (userId == null) {
            return;
        }
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title);
        n.setContent(content);
        n.setRefType(refType);
        n.setRefId(refId);
        n.setStatus("UNREAD");
        notifications.save(n);
    }

    public List<NotificationVO> list(Long userId, boolean unreadOnly) {
        List<Notification> list = unreadOnly
                ? notifications.findTop50ByUserIdAndStatusOrderByCreatedAtDesc(userId, "UNREAD")
                : notifications.findTop50ByUserIdOrderByCreatedAtDesc(userId);
        return list.stream().map(NotificationVO::of).toList();
    }

    public long unreadCount(Long userId) {
        return notifications.countByUserIdAndStatus(userId, "UNREAD");
    }

    @Transactional
    public void markRead(Long userId, Long id) {
        Notification n = notifications.findById(id)
                .orElseThrow(() -> BizException.notFound("通知不存在"));
        if (!n.getUserId().equals(userId)) {
            throw BizException.forbidden("只能操作自己的通知");
        }
        if (!"READ".equals(n.getStatus())) {
            n.setStatus("READ");
            n.setReadAt(Instant.now());
            notifications.save(n);
        }
    }

    @Transactional
    public void markAllRead(Long userId) {
        for (Notification n : notifications.findTop50ByUserIdAndStatusOrderByCreatedAtDesc(userId, "UNREAD")) {
            n.setStatus("READ");
            n.setReadAt(Instant.now());
            notifications.save(n);
        }
    }
}