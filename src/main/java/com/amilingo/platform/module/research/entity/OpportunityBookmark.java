package com.amilingo.platform.module.research.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
@Entity @Table(name="research_opportunity_bookmark",uniqueConstraints=@UniqueConstraint(columnNames={"user_id","project_id"})) @Getter @Setter
public class OpportunityBookmark {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private Long userId;
 @Column(nullable=false) private Long projectId;
}
