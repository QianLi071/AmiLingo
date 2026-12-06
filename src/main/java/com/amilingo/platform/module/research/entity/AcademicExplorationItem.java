package com.amilingo.platform.module.research.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity @Table(name="academic_exploration_item") @Getter @Setter
public class AcademicExplorationItem {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private Long userId;
    @Column(nullable=false, length=500) private String text;
    @Column(nullable=false) private LocalDateTime createdAt;
}
