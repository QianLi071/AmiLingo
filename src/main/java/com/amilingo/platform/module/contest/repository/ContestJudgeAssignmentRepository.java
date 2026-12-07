package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestJudgeAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContestJudgeAssignmentRepository extends JpaRepository<ContestJudgeAssignment, Long> {

    List<ContestJudgeAssignment> findByContestIdOrderByCreatedAtAsc(Long contestId);

    Optional<ContestJudgeAssignment> findByContestIdAndJudgeUserId(Long contestId, Long judgeUserId);

    boolean existsByContestIdAndJudgeUserId(Long contestId, Long judgeUserId);

    void deleteByContestIdAndJudgeUserId(Long contestId, Long judgeUserId);
}