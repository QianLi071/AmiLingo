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

/** 团队成员。唯一约束保证一个学生在一场比赛中只能属于一支队伍。 */
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "contest_team_members",
        uniqueConstraints = @UniqueConstraint(name = "uk_team_member_contest_user",
                columnNames = {"contest_id", "user_id"}),
        indexes = @Index(name = "idx_team_member_team", columnList = "team_id"))
public class ContestTeamMember {

    @Id
    @Column(name = "member_id", updatable = false, nullable = false, unique = true)
    private Long id;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "contest_id", nullable = false)
    private Long contestId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private LocalDateTime joinedAt;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = Snowflake.nextId();
        }
        if (joinedAt == null) {
            joinedAt = LocalDateTime.now();
        }
    }
}