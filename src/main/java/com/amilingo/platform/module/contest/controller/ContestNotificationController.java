package com.amilingo.platform.module.contest.controller;

import com.amilingo.platform.common.config.security.SecurityUtil;
import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.module.contest.dto.ContestDtos.NotificationSummary;
import com.amilingo.platform.module.contest.service.ContestNotificationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 竞赛区站内通知接口。 */
@RestController
@RequestMapping("/api/v1/contest/notifications")
public class ContestNotificationController {

    private final ContestNotificationService notificationService;

    public ContestNotificationController(ContestNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<NotificationSummary> list() {
        return ApiResponse.ok(notificationService.list(SecurityUtil.getCurrentUserId()));
    }

    /** 实时通知流；不支持 SSE 的客户端仍可使用轮询接口。 */
    @GetMapping("/stream")
    public SseEmitter stream() {
        return notificationService.subscribe(SecurityUtil.getCurrentUserId());
    }

    @PostMapping("/{id}/read")
    public ApiResponse<NotificationSummary> markRead(@PathVariable("id") Long id) {
        return ApiResponse.ok(notificationService.markRead(SecurityUtil.getCurrentUserId(), id));
    }

    @PostMapping("/read-all")
    public ApiResponse<NotificationSummary> markAllRead() {
        return ApiResponse.ok("All notifications marked as read",
                notificationService.markAllRead(SecurityUtil.getCurrentUserId()));
    }
}