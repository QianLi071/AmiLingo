package com.amilingo.platform.module.contest.entity;

import com.amilingo.platform.common.util.Snowflake;
import com.amilingo.platform.module.contest.enums.CompetitionStatus;
import com.amilingo.platform.module.contest.enums.RegistrationMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 竞赛区发布的比赛信息。 */
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "competitions", indexes = {
        @Index(name = "idx_competition_category", columnList = "category"),
        @Index(name = "idx_competition_deadline", columnList = "registration_deadline")
})
public class Competition {

    @Id
    @Column(name = "contest_id", updatable = false, nullable = false, unique = true)
    private Long id;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "category", length = 64)
    private String category;

    @Column(name = "organizer", length = 200)
    private String organizer;

    @Column(name = "location", length = 200)
    private String location;

    @Column(name = "contest_date")
    private LocalDate contestDate;

    @Column(name = "registration_deadline")
    private LocalDate registrationDeadline;

    /** 学生最晚可以取消报名的日期；为空时以报名截止日期为准。 */
    @Column(name = "cancellation_deadline")
    private LocalDate cancellationDeadline;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private CompetitionStatus status;

    @Column(name = "capacity")
    private Integer capacity;

    /** true 表示报名后需要老师审核通过才算成功。 */
    @Column(name = "requires_approval", nullable = false)
    private boolean requiresApproval;

    /** 报名方式：个人或团队；历史数据为空时按个人处理。 */
    @Enumerated(EnumType.STRING)
    @Column(name = "registration_mode", length = 16)
    private RegistrationMode registrationMode;

    /** 团队赛每队最大人数；为空时默认 4 人。 */
    @Column(name = "max_team_size")
    private Integer maxTeamSize;

    /** 作品提交截止日期；为空表示不限制。 */
    @Column(name = "submission_deadline")
    private LocalDate submissionDeadline;

    /** 结果是否已发布；未发布时学生看不到最终排行榜与奖项。 */
    @Column(name = "results_published")
    private Boolean resultsPublished;

    /** 是否盲评：开启后评委看不到参赛者/队伍名称。 */
    @Column(name = "blind_review")
    private Boolean blindReview;

    /** 评分截止日期；为空表示不限制。 */
    @Column(name = "judge_deadline")
    private LocalDate judgeDeadline;

    @Column(name = "contact", length = 200)
    private String contact;

    @Lob
    @Column(name = "description", length = 65535)
    private String description;

    /** AI-generated long-form report shown on the competition detail page. */
    @Lob
    @Column(name = "article", length = 65535)
    private String article;

    /** 发布者的主站用户 ID。 */
    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = Snowflake.nextId();
        }
        if (status == null) {
            status = CompetitionStatus.PUBLISHED;
        }
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public boolean isTeamMode() {
        return registrationMode == RegistrationMode.TEAM;
    }

    public int effectiveMaxTeamSize() {
        return maxTeamSize == null || maxTeamSize < 2 ? 4 : maxTeamSize;
    }

    public boolean isResultsPublished() {
        return Boolean.TRUE.equals(resultsPublished);
    }

    public boolean isBlindReview() {
        return Boolean.TRUE.equals(blindReview);
    }
}