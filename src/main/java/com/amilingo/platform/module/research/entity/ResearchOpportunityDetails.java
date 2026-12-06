package com.amilingo.platform.module.research.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Entity @Table(name="research_opportunity_details") @Getter @Setter
public class ResearchOpportunityDetails {
 @Id private Long projectId;
 @Column(nullable=false) private Long ownerUserId;
 @Column(length=300) private String requirements;
 @Column(length=100) private String workingLanguage;
 @Column(length=100) private String participationMode;
 private Integer weeklyHours;
 private LocalDate applicationDeadline;
 @Column(length=500) private String preparationMaterials;
 @Column(length=500) private String sourceUrl;
 private LocalDateTime updatedAt;
}
