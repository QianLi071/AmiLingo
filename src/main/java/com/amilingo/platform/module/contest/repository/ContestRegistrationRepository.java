package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestRegistration;
import com.amilingo.platform.module.contest.enums.RegistrationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContestRegistrationRepository extends JpaRepository<ContestRegistration, Long> {

    Optional<ContestRegistration> findByContestIdAndUserId(Long contestId, Long userId);

    List<ContestRegistration> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<ContestRegistration> findByUserIdAndStatus(Long userId, RegistrationStatus status);

    List<ContestRegistration> findByContestIdAndStatusOrderByCreatedAtAsc(Long contestId, RegistrationStatus status);

    long countByContestIdAndStatus(Long contestId, RegistrationStatus status);
}