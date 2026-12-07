package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestNotification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ContestNotificationRepository extends JpaRepository<ContestNotification, Long> {

    List<ContestNotification> findTop30ByUserIdOrderByCreatedAtDesc(Long userId);

    List<ContestNotification> findByUserIdAndReadFalse(Long userId);

    Optional<ContestNotification> findByIdAndUserId(Long id, Long userId);

    long countByUserIdAndReadFalse(Long userId);

    /** 赛前一天提醒去重：同一场比赛当天是否已经发过提醒。 */
    boolean existsByContestIdAndTypeAndCreatedAtAfter(Long contestId, String type, LocalDateTime after);
}