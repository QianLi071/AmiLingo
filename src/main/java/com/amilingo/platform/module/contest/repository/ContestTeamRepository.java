package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestTeam;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContestTeamRepository extends JpaRepository<ContestTeam, Long> {

    Optional<ContestTeam> findByInviteCodeIgnoreCase(String inviteCode);

    List<ContestTeam> findByContestIdOrderByCreatedAtDesc(Long contestId);

    Optional<ContestTeam> findByContestIdAndCaptainUserId(Long contestId, Long captainUserId);

    boolean existsByInviteCodeIgnoreCase(String inviteCode);
}