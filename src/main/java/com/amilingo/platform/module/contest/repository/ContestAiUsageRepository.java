package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestAiUsage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface ContestAiUsageRepository extends JpaRepository<ContestAiUsage, Long> {

    Optional<ContestAiUsage> findByUserIdAndUsageDate(Long userId, LocalDate usageDate);
}