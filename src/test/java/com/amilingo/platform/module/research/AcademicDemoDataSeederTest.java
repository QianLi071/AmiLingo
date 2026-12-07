package com.amilingo.platform.module.research;

import com.amilingo.platform.module.paper.repository.PaperRepository;
import com.amilingo.platform.module.patent.repository.PatentRepository;
import com.amilingo.platform.module.research.repository.*;
import com.amilingo.platform.module.research.entity.ResearchProject;
import com.amilingo.platform.module.research.entity.ProjectTask;
import com.amilingo.platform.module.research.service.AcademicDemoDataSeeder;
import com.amilingo.platform.module.user.entity.user.User;
import com.amilingo.platform.module.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.List;
import java.util.Optional;
import static org.mockito.Mockito.*;

class AcademicDemoDataSeederTest {
    @Test void seedsOnlyAnExistingConfiguredAccount() throws Exception {
        var users=mock(UserRepository.class);var papers=mock(PaperRepository.class);
        var patents=mock(PatentRepository.class);var projects=mock(ResearchProjectRepository.class);
        var tasks=mock(ProjectTaskRepository.class);var entries=mock(ResearchTimeEntryRepository.class);
        var milestoneRows=mock(ProjectMilestoneRepository.class);
        var draftRows=mock(com.amilingo.platform.module.paper.repository.PaperDraftVersionRepository.class);
        var seeder=new AcademicDemoDataSeeder(users,papers,patents,projects,tasks,entries,mock(AcademicExplorationRepository.class),
                milestoneRows,mock(ResearchTimeAllocationRepository.class),mock(ResearchTimeBlockRepository.class),
                draftRows,mock(com.amilingo.platform.module.paper.repository.PaperOutlineSectionRepository.class),mock(PasswordEncoder.class));
        seeder.run(new DefaultApplicationArguments());
        verifyNoInteractions(users,papers,patents,projects,tasks,entries);
        ReflectionTestUtils.setField(seeder,"demoEmail","demo@example.test");
        seeder.run(new DefaultApplicationArguments());
        verify(users).findUserByEmail("demo@example.test");
        verifyNoInteractions(papers,patents,projects,tasks,entries);
        var user=new User();user.setId(42L);
        when(users.findUserByEmail("demo@example.test")).thenReturn(Optional.of(user));
        when(papers.findByUserIdOrderByCreatedAtDesc(42L)).thenReturn(List.of());
        when(patents.findByUserIdOrderByCreatedAtDesc(42L)).thenReturn(List.of());
        when(projects.findByUserIdOrderByCreatedAtDesc(42L)).thenReturn(List.of());
        when(papers.save(any())).thenAnswer(call->{com.amilingo.platform.module.paper.entity.Paper p=call.getArgument(0);p.setId(7L);return p;});
        when(projects.save(any())).thenAnswer(call->{ResearchProject p=call.getArgument(0);p.setId(8L);return p;});
        when(tasks.save(any())).thenAnswer(call->{ProjectTask t=call.getArgument(0);t.setId(9L);return t;});
        seeder.run(new DefaultApplicationArguments());
        verify(papers).save(argThat(p->p.getUserId().equals(42L) && p.getTitle().startsWith("[Demo]")));
        verify(patents).save(argThat(p->p.getUserId().equals(42L) && p.getName().startsWith("[Demo]")));
        verify(projects,times(2)).save(any());
        verify(milestoneRows,times(4)).save(any());
        verify(draftRows,times(3)).save(any());
        verify(entries,atLeast(45)).save(any());
    }
}
