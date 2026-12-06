package com.amilingo.platform.module.research.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;

@Entity @Table(name = "research_time_entry", indexes = @Index(name = "idx_research_entry_user_day", columnList = "user_id,work_date"))
@Getter @Setter
public class ResearchTimeEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private Long userId;
    @Column(nullable = false) private Long projectId;
    @Column(nullable = false) private Long taskId;
    @Column(nullable = false) private LocalDate workDate;
    @Column(nullable = false) private Integer minutes;
    @Column(length = 500) private String note;
}
