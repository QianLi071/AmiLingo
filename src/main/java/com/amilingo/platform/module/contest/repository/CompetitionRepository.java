package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.enums.CompetitionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CompetitionRepository extends JpaRepository<Competition, Long> {

    List<Competition> findAllByOrderByCreatedAtDesc();

    List<Competition> findByCreatedByOrderByCreatedAtDesc(Long createdBy);

    List<Competition> findByContestDateAndStatusIn(LocalDate contestDate, Collection<CompetitionStatus> statuses);

    /** 详情页相关推荐：同分类、非当前比赛、仍然公开的最近几场。 */
    List<Competition> findTop3ByCategoryIgnoreCaseAndIdNotAndStatusInOrderByCreatedAtDesc(
            String category, Long id, Collection<CompetitionStatus> statuses);

    @Query("""
            select distinct c.category
            from Competition c
            where c.status not in :excluded and c.category is not null and c.category <> ''
            order by c.category
            """)
    List<String> findVisibleCategories(@Param("excluded") Collection<CompetitionStatus> excluded);

    /**
     * 数据库侧筛选、排序与分页。popular 通过报名数子查询排序，避免把整表加载到内存。
     * 注意：使用原生 SQL 以支持 order by 聚合子查询，兼容 MySQL 与 H2(MySQL 模式)。
     */
    @Query(value = """
            select c.*
            from competitions c
            left join (
                select r.contest_id, count(*) as cnt
                from contest_registrations r
                where r.status = 'REGISTERED'
                group by r.contest_id
            ) rc on rc.contest_id = c.contest_id
            where c.status not in ('DRAFT', 'CANCELLED')
              and (:categoryFilter is null or lower(c.category) = lower(:categoryFilter))
              and (:keywordFilter is null
                   or lower(c.title) like :keywordFilter
                   or lower(c.organizer) like :keywordFilter
                   or lower(c.location) like :keywordFilter
                   or lower(c.category) like :keywordFilter)
              and (:statusFilter = 'ALL'
                   or (:statusFilter = 'OPEN'
                       and c.status = 'PUBLISHED'
                       and (c.registration_deadline is null or c.registration_deadline >= :today))
                   or (:statusFilter = 'CLOSED'
                       and (c.status <> 'PUBLISHED'
                           or (c.registration_deadline is not null and c.registration_deadline < :today))))
            order by
              case when :sort = 'deadline'
                   then case when c.registration_deadline is null then 1 else 0 end end asc,
              case when :sort = 'deadline' then c.registration_deadline end asc,
              case when :sort = 'popular' then coalesce(rc.cnt, 0) end desc,
              case when :sort = 'newest' then c.created_at end desc,
              c.created_at desc
            limit :limit offset :offset
            """, nativeQuery = true)
    List<Competition> searchVisible(@Param("keywordFilter") String keywordFilter,
                                    @Param("categoryFilter") String categoryFilter,
                                    @Param("statusFilter") String statusFilter,
                                    @Param("sort") String sort,
                                    @Param("today") LocalDate today,
                                    @Param("limit") int limit,
                                    @Param("offset") long offset);

    @Query(value = """
            select count(*)
            from competitions c
            where c.status not in ('DRAFT', 'CANCELLED')
              and (:categoryFilter is null or lower(c.category) = lower(:categoryFilter))
              and (:keywordFilter is null
                   or lower(c.title) like :keywordFilter
                   or lower(c.organizer) like :keywordFilter
                   or lower(c.location) like :keywordFilter
                   or lower(c.category) like :keywordFilter)
              and (:statusFilter = 'ALL'
                   or (:statusFilter = 'OPEN'
                       and c.status = 'PUBLISHED'
                       and (c.registration_deadline is null or c.registration_deadline >= :today))
                   or (:statusFilter = 'CLOSED'
                       and (c.status <> 'PUBLISHED'
                           or (c.registration_deadline is not null and c.registration_deadline < :today))))
            """, nativeQuery = true)
    long countVisible(@Param("keywordFilter") String keywordFilter,
                      @Param("categoryFilter") String categoryFilter,
                      @Param("statusFilter") String statusFilter,
                      @Param("today") LocalDate today);

    /** 报名时锁定比赛行，避免并发请求同时通过名额校验。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Competition c where c.id = :id")
    Optional<Competition> findByIdForUpdate(@Param("id") Long id);
}