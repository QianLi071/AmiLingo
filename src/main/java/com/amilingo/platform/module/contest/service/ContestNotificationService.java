package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.dto.ContestDtos.NotificationSummary;
import com.amilingo.platform.module.contest.dto.ContestDtos.NotificationView;
import com.amilingo.platform.module.contest.entity.ContestNotification;
import com.amilingo.platform.module.contest.repository.ContestNotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/** 竞赛区站内通知：报名、候补、取消与比赛状态变化。 */
@Service
public class ContestNotificationService {

    private final ContestNotificationRepository notificationRepository;
    private final ContestNotificationStream notificationStream;

    public ContestNotificationService(ContestNotificationRepository notificationRepository,
                                      ContestNotificationStream notificationStream) {
        this.notificationRepository = notificationRepository;
        this.notificationStream = notificationStream;
    }

    @Transactional
    public void notify(Long userId, Long contestId, String type, String message) {
        if (userId == null || userId == 0L) {
            return;
        }
        ContestNotification saved = notificationRepository.save(ContestNotification.builder()
                .userId(userId)
                .contestId(contestId)
                .type(type)
                .message(trim(message, 500))
                .build());
        // 在线用户立即收到事件；未连接的用户继续通过轮询拉取。
        notificationStream.publish(userId, toView(saved));
    }

    /** 打开通知的 SSE 长连接。 */
    public SseEmitter subscribe(Long userId) {
        return notificationStream.subscribe(userId);
    }

    @Transactional(readOnly = true)
    public NotificationSummary list(Long userId) {
        List<NotificationView> items = notificationRepository
                .findTop30ByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toView)
                .toList();
        return new NotificationSummary(items, notificationRepository.countByUserIdAndReadFalse(userId));
    }

    @Transactional
    public NotificationSummary markRead(Long userId, Long notificationId) {
        ContestNotification notification = notificationRepository
                .findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Notification not found."));
        notification.setRead(true);
        notificationRepository.save(notification);
        return list(userId);
    }

    @Transactional
    public NotificationSummary markAllRead(Long userId) {
        List<ContestNotification> unread = notificationRepository.findByUserIdAndReadFalse(userId);
        unread.forEach(notification -> notification.setRead(true));
        notificationRepository.saveAll(unread);
        return list(userId);
    }

    private NotificationView toView(ContestNotification notification) {
        return new NotificationView(
                String.valueOf(notification.getId()),
                notification.getContestId() == null ? null : String.valueOf(notification.getContestId()),
                notification.getType(),
                notification.getMessage(),
                notification.isRead(),
                notification.getCreatedAt()
        );
    }

    private String trim(String value, int max) {
        if (value == null) {
            return "";
        }
        String cleaned = value.trim();
        return cleaned.length() <= max ? cleaned : cleaned.substring(0, max);
    }
}