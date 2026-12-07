package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestJudgingAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContestJudgingAssignmentRepository extends JpaRepository<ContestJudgingAssignment, Long> {

    List<ContestJudgingAssignment> findBySubmissionIdOrderByCreatedAtAsc(Long submissionId);

    boolean existsBySubmissionIdAndJudgeUserId(Long submissionId, Long judgeUserId);

    boolean existsByJudgeUserIdAndSubmissionIdIn(Long judgeUserId, List<Long> submissionIds);

    void deleteBySubmissionIdAndJudgeUserId(Long submissionId, Long judgeUserId);
}