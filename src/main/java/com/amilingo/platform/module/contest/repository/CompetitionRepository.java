package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.Competition;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompetitionRepository extends JpaRepository<Competition, Long> {

    List<Competition> findAllByOrderByCreatedAtDesc();

    List<Competition> findByCreatedByOrderByCreatedAtDesc(Long createdBy);

    /** 报名时锁定比赛行，避免并发请求同时通过名额校验。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Competition c where c.id = :id")
    Optional<Competition> findByIdForUpdate(@Param("id") Long id);
}