package com.amilingo.platform.module.research.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
@Entity @Table(name="research_exploration_activity") @Getter @Setter
public class ExplorationActivity {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private Long userId;
 @Column(nullable=false,length=30) private String activityType;
 @Column(nullable=false,length=1000) private String response;
 @Column(length=1000) private String reflection;
 @Column(nullable=false) private LocalDateTime createdAt;
}
