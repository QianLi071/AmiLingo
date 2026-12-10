package com.amilingo.platform.module.contest.entity;

import com.amilingo.platform.common.util.Snowflake;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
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

/** 评委对某份作品的打分；同一评委对同一作品只保留一条记录。 */
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "contest_judge_scores",
        uniqueConstraints = @UniqueConstraint(name = "uk_judge_score_submission_judge",
                columnNames = {"submission_id", "judge_user_id"}),
        indexes = @Index(name = "idx_judge_score_submission", columnList = "submission_id"))
public class ContestJudgeScore {

    @Id
    @Column(name = "score_id", updatable = false, nullable = false, unique = true)
    private Long id;

    @Column(name = "submission_id", nullable = false)
    private Long submissionId;

    @Column(name = "judge_user_id", nullable = false)
    private Long judgeUserId;

    /** 0-100 分。 */
    @Column(name = "score", nullable = false)
    private Integer score;

    /** 分维度评分：内容、创意、表达，均可为空。 */
    @Column(name = "content_score")
    private Integer contentScore;

    @Column(name = "creativity_score")
    private Integer creativityScore;

    @Column(name = "expression_score")
    private Integer expressionScore;

    @Column(name = "comment", length = 2000)
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = Snowflake.nextId();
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
}