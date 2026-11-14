package com.hiking.afw.controller;

import com.hiking.afw.security.CurrentUser;
import com.hiking.afw.service.NotificationService;
import com.hiking.afw.vo.NotificationVO;
import com.hiking.common.ApiResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 站内通知（R13 / R17 / R27）：备案状态变化、预警、超时升级都到这里。 */
@RestController
@RequestMapping("/api/v1/app/notifications")
public class NotificationController {

    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public ApiResult<List<NotificationVO>> list(@RequestParam(defaultValue = "false") boolean unreadOnly) {
        return ApiResult.ok(notifications.list(CurrentUser.id(), unreadOnly));
    }

    @GetMapping("/unread-count")
    public ApiResult<Map<String, Object>> unreadCount() {
        return ApiResult.ok(Map.of("unread", notifications.unreadCount(CurrentUser.id())));
    }

    @PostMapping("/{id}/read")
    public ApiResult<Void> read(@PathVariable Long id) {
        notifications.markRead(CurrentUser.id(), id);
        return ApiResult.ok();
    }

    @PostMapping("/read-all")
    public ApiResult<Void> readAll() {
        notifications.markAllRead(CurrentUser.id());
        return ApiResult.ok();
    }
}