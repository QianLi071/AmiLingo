package com.amilingo.platform.module.research.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "research_time_block", indexes = @Index(name = "idx_research_time_user_day", columnList = "user_id,day_of_week"))
@Getter @Setter
public class ResearchTimeBlock {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private Long userId;
    @Column(nullable = false) private Integer dayOfWeek;
    @Column(nullable = false) private Integer startMinute;
    @Column(nullable = false) private Integer endMinute;
}
