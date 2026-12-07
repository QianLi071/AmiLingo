package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ContestSubmissionRepository extends JpaRepository<ContestSubmission, Long> {

    Optional<ContestSubmission> findByContestIdAndUserId(Long contestId, Long userId);

    Optional<ContestSubmission> findByContestIdAndTeamId(Long contestId, Long teamId);

    List<ContestSubmission> findByContestIdOrderBySubmittedAtAsc(Long contestId);

    List<ContestSubmission> findByUserIdOrderBySubmittedAtDesc(Long userId);

    long countByContestIdIn(Collection<Long> contestIds);
}