package com.amilingo.platform.module.research.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

/** A student's optional academic exploration, independent of formal projects. */
@Entity @Table(name="academic_exploration") @Getter @Setter
public class AcademicExploration {
    @Id private Long userId;
    @Column(nullable=false, length=20) private String goal;
    @Column(length=200) private String interest;
    @Column(nullable=false, length=20) private String experience;
    @Column(nullable=false, length=20) private String weeklyTime;
    @Column(nullable=false) private LocalDateTime updatedAt;
    /** Null until the student explicitly finishes the first academic check-in. */
    private LocalDateTime completedAt;
}
