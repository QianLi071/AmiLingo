package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestTeamMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ContestTeamMemberRepository extends JpaRepository<ContestTeamMember, Long> {

    List<ContestTeamMember> findByTeamIdOrderByJoinedAtAsc(Long teamId);

    List<ContestTeamMember> findByTeamIdInOrderByJoinedAtAsc(Collection<Long> teamIds);

    Optional<ContestTeamMember> findByContestIdAndUserId(Long contestId, Long userId);

    Optional<ContestTeamMember> findByTeamIdAndUserId(Long teamId, Long userId);

    boolean existsByContestIdAndUserId(Long contestId, Long userId);

    long countByTeamId(Long teamId);

    void deleteByTeamId(Long teamId);
}