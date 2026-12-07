package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestJudgeScore;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ContestJudgeScoreRepository extends JpaRepository<ContestJudgeScore, Long> {

    List<ContestJudgeScore> findBySubmissionId(Long submissionId);

    List<ContestJudgeScore> findBySubmissionIdIn(Collection<Long> submissionIds);

    Optional<ContestJudgeScore> findBySubmissionIdAndJudgeUserId(Long submissionId, Long judgeUserId);
}