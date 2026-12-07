package com.amilingo.platform.module.contest.entity;

import com.amilingo.platform.common.util.Snowflake;
import com.amilingo.platform.module.contest.enums.CompetitionStatus;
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
}