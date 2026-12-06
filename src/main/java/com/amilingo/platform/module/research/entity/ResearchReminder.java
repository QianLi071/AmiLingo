package com.amilingo.platform.module.research.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity @Table(name = "research_reminder", indexes = @Index(name = "idx_research_reminder_user_due", columnList = "user_id,remind_at"))
@Getter @Setter
public class ResearchReminder {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private Long userId;
    @Column(nullable = false) private Long projectId;
    @Column(nullable = false) private Long taskId;
    @Column(nullable = false) private LocalDateTime remindAt;
    private LocalDateTime dismissedAt;
}
