package com.amilingo.platform.module.research.service;
import com.amilingo.platform.module.research.dto.ResearchProjectDTO;
import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.repository.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ResearchProjectServiceTest {
 final ResearchProjectRepository repo=mock(ResearchProjectRepository.class);
 final ProjectMemberRepository members=mock(ProjectMemberRepository.class);
 final ResearchProjectService service=new ResearchProjectService(repo,members);
 @Test void createCannotForgeApproval(){var dto=ResearchProjectDTO.builder().userId(1L).projectName("项目").applicationStatus("APPROVED").build();assertThrows(IllegalArgumentException.class,()->service.create(dto));verify(repo,never()).save(any());}
 @Test void newProjectStartsDraft(){when(repo.save(any())).thenAnswer(i->{ResearchProject p=i.getArgument(0);p.setId(10L);return p;});var result=service.create(ResearchProjectDTO.builder().userId(1L).projectName("项目").build());assertEquals("DRAFT",result.getApplicationStatus());verify(members).save(argThat(m->"OWNER".equals(m.getRole())&&m.getUserId()==1L));}
 @Test void opportunitiesExcludeFinishedAndSuspendedProjects(){when(repo.findByApplicationStatusOrderByCreatedAtDesc("APPROVED")).thenReturn(List.of(ResearchProject.builder().id(1L).status("ONGOING").build(),ResearchProject.builder().id(2L).status("COMPLETED").build(),ResearchProject.builder().id(3L).status("SUSPENDED").build()));assertEquals(List.of(1L),service.listOpportunities().stream().map(ResearchProjectDTO::getId).toList());}
}
