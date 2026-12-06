package com.amilingo.platform.module.research.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
@Entity @Table(name="academic_decision_record") @Getter @Setter
public class AcademicDecisionRecord {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private Long userId;
 @Column(nullable=false,length=30) private String kind;
 @Column(length=200) private String title;
 @Column(columnDefinition="TEXT") private String description;
 @Column(columnDefinition="TEXT") private String evidence;
 @Column(columnDefinition="TEXT") private String concerns;
 @Column(nullable=false,length=30) private String decision;
 @Column(nullable=false) private LocalDateTime updatedAt;
 private Long paperId;
 private Long projectId;
}
