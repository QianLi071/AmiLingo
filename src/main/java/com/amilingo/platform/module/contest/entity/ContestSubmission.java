package com.amilingo.platform.module.contest.entity;

import com.amilingo.platform.common.util.Snowflake;
import com.amilingo.platform.module.contest.enums.SubmissionStatus;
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
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 竞赛作品提交。个人赛按用户唯一，团队赛由队长代表队伍提交。 */
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "contest_submissions",
        uniqueConstraints = @UniqueConstraint(name = "uk_contest_submission_user",
                columnNames = {"contest_id", "user_id"}),
        indexes = {
                @Index(name = "idx_contest_submission_contest", columnList = "contest_id"),
                @Index(name = "idx_contest_submission_team", columnList = "team_id")
        })
public class ContestSubmission {

    @Id
    @Column(name = "submission_id", updatable = false, nullable = false, unique = true)
    private Long id;

    @Column(name = "contest_id", nullable = false)
    private Long contestId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** 团队赛提交时记录队伍 ID，个人赛为空。 */
    @Column(name = "team_id")
    private Long teamId;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Lob
    @Column(name = "content", length = 65535)
    private String content;

    @Column(name = "link", length = 500)
    private String link;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private SubmissionStatus status;

    /** 奖项：GOLD / SILVER / BRONZE / HONORABLE / PARTICIPATION，可为空。 */
    @Column(name = "award", length = 32)
    private String award;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private LocalDateTime submittedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = Snowflake.nextId();
        }
        if (status == null) {
            status = SubmissionStatus.SUBMITTED;
        }
        LocalDateTime now = LocalDateTime.now();
        if (submittedAt == null) {
            submittedAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}