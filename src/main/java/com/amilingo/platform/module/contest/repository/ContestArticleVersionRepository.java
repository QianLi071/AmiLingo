package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestArticleVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContestArticleVersionRepository extends JpaRepository<ContestArticleVersion, Long> {

    List<ContestArticleVersion> findByContestIdOrderByCreatedAtDesc(Long contestId);
}