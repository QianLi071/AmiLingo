package com.amilingo.platform.module.research.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
@Entity @Table(name="academic_guidance_channel") @Getter @Setter
public class AcademicGuidanceChannel {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private Long ownerUserId;
 @Column(nullable=false,length=150) private String name;
 @Column(nullable=false,length=30) private String kind;
 @Column(length=500) private String sourceUrl;
 @Column(length=500) private String contactInstructions;
 @Column(nullable=false) private LocalDateTime updatedAt;
}
