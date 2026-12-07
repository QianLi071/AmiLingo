package com.amilingo.platform.module.contest.entity;

import com.amilingo.platform.common.util.Snowflake;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 被分配到某场比赛的评委。 */
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "contest_judge_assignments",
        uniqueConstraints = @UniqueConstraint(name = "uk_contest_judge",
                columnNames = {"contest_id", "judge_user_id"}),
        indexes = @Index(name = "idx_contest_judge_contest", columnList = "contest_id"))
public class ContestJudgeAssignment {

    @Id
    @Column(name = "assignment_id", updatable = false, nullable = false, unique = true)
    private Long id;

    @Column(name = "contest_id", nullable = false)
    private Long contestId;

    @Column(name = "judge_user_id", nullable = false)
    private Long judgeUserId;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = Snowflake.nextId();
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}