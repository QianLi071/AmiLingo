package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContestAuditLogRepository extends JpaRepository<ContestAuditLog, Long> {

    List<ContestAuditLog> findTop100ByContestIdOrderByCreatedAtDesc(Long contestId);
}