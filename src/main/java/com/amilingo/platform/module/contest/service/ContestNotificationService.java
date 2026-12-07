package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.dto.ContestDtos.NotificationSummary;
import com.amilingo.platform.module.contest.dto.ContestDtos.NotificationView;
import com.amilingo.platform.module.contest.entity.ContestNotification;
import com.amilingo.platform.module.contest.repository.ContestNotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 竞赛区站内通知：报名、候补、取消与比赛状态变化。 */
@Service
public class ContestNotificationService {

    private final ContestNotificationRepository notificationRepository;

    public ContestNotificationService(ContestNotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public void notify(Long userId, Long contestId, String type, String message) {
        if (userId == null || userId == 0L) {
            return;
        }
        notificationRepository.save(ContestNotification.builder()
                .userId(userId)
                .contestId(contestId)
                .type(type)
                .message(trim(message, 500))
                .build());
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