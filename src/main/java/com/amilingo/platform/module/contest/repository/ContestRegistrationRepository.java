package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestRegistration;
import com.amilingo.platform.module.contest.enums.RegistrationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ContestRegistrationRepository extends JpaRepository<ContestRegistration, Long> {

    Optional<ContestRegistration> findByContestIdAndUserId(Long contestId, Long userId);

    List<ContestRegistration> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<ContestRegistration> findByUserIdAndStatus(Long userId, RegistrationStatus status);

    List<ContestRegistration> findByContestIdAndStatusOrderByCreatedAtAsc(Long contestId, RegistrationStatus status);

    List<ContestRegistration> findByContestIdAndStatusInOrderByCreatedAtAsc(
            Long contestId, Collection<RegistrationStatus> statuses);

    Optional<ContestRegistration> findFirstByContestIdAndStatusOrderByCreatedAtAsc(
            Long contestId, RegistrationStatus status);

    long countByContestIdAndStatus(Long contestId, RegistrationStatus status);

    /** 批量统计多场比赛的报名数，避免列表页逐条查询造成 N+1。 */
    @Query("""
            select r.contestId, r.status, count(r)
            from ContestRegistration r
            where r.contestId in :contestIds and r.status in :statuses
            group by r.contestId, r.status
            """)
    List<Object[]> countGroupedByContestIds(@Param("contestIds") Collection<Long> contestIds,
                                            @Param("statuses") Collection<RegistrationStatus> statuses);
}