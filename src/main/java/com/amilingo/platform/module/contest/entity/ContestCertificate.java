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

/** 已签发的竞赛证书，带唯一编号用于公开校验。 */
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "contest_certificates",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_certificate_code", columnNames = "code"),
                @UniqueConstraint(name = "uk_certificate_contest_user", columnNames = {"contest_id", "user_id"})
        },
        indexes = @Index(name = "idx_certificate_contest", columnList = "contest_id"))
public class ContestCertificate {

    @Id
    @Column(name = "certificate_id", updatable = false, nullable = false, unique = true)
    private Long id;

    @Column(name = "code", nullable = false, length = 16)
    private String code;

    @Column(name = "contest_id", nullable = false)
    private Long contestId;

    @Column(name = "submission_id", nullable = false)
    private Long submissionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "team_id")
    private Long teamId;

    @Column(name = "award", length = 32)
    private String award;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private LocalDateTime issuedAt;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = Snowflake.nextId();
        }
        if (issuedAt == null) {
            issuedAt = LocalDateTime.now();
        }
    }
}