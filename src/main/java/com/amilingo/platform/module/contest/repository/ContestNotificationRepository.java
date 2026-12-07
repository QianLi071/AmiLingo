package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestNotification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ContestNotificationRepository extends JpaRepository<ContestNotification, Long> {

    List<ContestNotification> findTop30ByUserIdOrderByCreatedAtDesc(Long userId);

    List<ContestNotification> findByUserIdAndReadFalse(Long userId);

    Optional<ContestNotification> findByIdAndUserId(Long id, Long userId);

    long countByUserIdAndReadFalse(Long userId);
}