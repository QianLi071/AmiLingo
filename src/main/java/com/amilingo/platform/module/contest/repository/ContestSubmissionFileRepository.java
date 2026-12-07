package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestSubmissionFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContestSubmissionFileRepository extends JpaRepository<ContestSubmissionFile, Long> {

    List<ContestSubmissionFile> findBySubmissionIdOrderByCreatedAtAsc(Long submissionId);
}