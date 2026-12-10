package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestCertificate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ContestCertificateRepository extends JpaRepository<ContestCertificate, Long> {

    Optional<ContestCertificate> findByContestIdAndUserId(Long contestId, Long userId);

    Optional<ContestCertificate> findByCodeIgnoreCase(String code);
}