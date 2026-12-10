package com.amilingo.platform.module.contest.entity;

import com.amilingo.platform.common.util.Snowflake;
import com.amilingo.platform.module.contest.enums.TeamStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/** 团队赛队伍。同一学生同一比赛只能加入一支队伍（由成员表唯一约束保证）。 */
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "contest_teams",
        uniqueConstraints = @UniqueConstraint(name = "uk_contest_team_invite", columnNames = "invite_code"),
        indexes = {
                @Index(name = "idx_contest_team_contest", columnList = "contest_id"),
                @Index(name = "idx_contest_team_captain", columnList = "captain_user_id")
        })
public class ContestTeam {

    @Id
    @Column(name = "team_id", updatable = false, nullable = false, unique = true)
    private Long id;

    @Column(name = "contest_id", nullable = false)
    private Long contestId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "invite_code", nullable = false, length = 16)
    private String inviteCode;

    @Column(name = "captain_user_id", nullable = false)
    private Long captainUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private TeamStatus status;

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
            status = TeamStatus.FORMING;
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