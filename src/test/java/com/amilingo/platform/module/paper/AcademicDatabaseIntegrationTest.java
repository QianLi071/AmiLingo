package com.amilingo.platform.module.paper;

import com.amilingo.platform.common.config.security.AuthenticatedUser;
import com.amilingo.platform.module.paper.entity.Paper;
import com.amilingo.platform.module.paper.repository.PaperRepository;
import com.amilingo.platform.common.config.security.SecurityUtil;
import com.amilingo.platform.module.patent.entity.Patent;
import com.amilingo.platform.module.patent.repository.PatentRepository;
import com.amilingo.platform.module.research.entity.ResearchProject;
import com.amilingo.platform.module.research.repository.ResearchProjectRepository;
import com.amilingo.platform.module.research.entity.ResearchTimeBlock;
import com.amilingo.platform.module.research.entity.ResearchTimeAllocation;
import com.amilingo.platform.module.research.entity.ResearchTimeEntry;
import com.amilingo.platform.module.research.entity.ResearchReminder;
import com.amilingo.platform.module.research.entity.AcademicExploration;
import com.amilingo.platform.module.research.repository.AcademicExplorationRepository;
import com.amilingo.platform.module.research.repository.ResearchTimeBlockRepository;
import com.amilingo.platform.module.research.repository.ResearchTimeAllocationRepository;
import com.amilingo.platform.module.research.repository.ResearchTimeEntryRepository;
import com.amilingo.platform.module.research.repository.ResearchReminderRepository;
import com.amilingo.platform.module.user.entity.user.User;
import com.amilingo.platform.module.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** Verifies that academic records use the login module's users table and datasource. */
@SpringBootTest(classes = AcademicDatabaseIntegrationTest.DatabaseOnly.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.data.redis.repositories.enabled=false")
@ActiveProfiles("dev")
@Transactional
class AcademicDatabaseIntegrationTest {
    @Autowired UserRepository users;
    @Autowired PaperRepository papers;
    @Autowired PatentRepository patents;
    @Autowired ResearchProjectRepository projects;
    @Autowired ResearchTimeBlockRepository timeBlocks;
    @Autowired ResearchTimeAllocationRepository allocations;
    @Autowired ResearchTimeEntryRepository entries;
    @Autowired ResearchReminderRepository reminders;
    @Autowired AcademicExplorationRepository explorations;

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan(basePackages = "com.amilingo.platform")
    @EnableJpaRepositories(basePackages = "com.amilingo.platform.module",
            includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                    classes = {UserRepository.class, PaperRepository.class,
                            PatentRepository.class, ResearchProjectRepository.class,
                            ResearchTimeBlockRepository.class, ResearchTimeAllocationRepository.class,
                            ResearchTimeEntryRepository.class, ResearchReminderRepository.class,
                            AcademicExplorationRepository.class}))
    static class DatabaseOnly { }

    @Test
    void academicRecordsBelongToAnAuthenticatedUserInTheSameDatabase() {
        User user = new User();
        user.setId(910001L);
        user.setUsername("academic-db-smoke");
        user.setPasswordHash("test-only-hash");
        users.saveAndFlush(user);

        AuthenticatedUser principal = AuthenticatedUser.builder()
                .userId(user.getId()).username(user.getUsername())
                .password(user.getPasswordHash()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        try {
            long currentUser = SecurityUtil.getCurrentAuthenticatedUser().getUserId();
            assertEquals(user.getId(), currentUser);

            Paper paper = new Paper();
            paper.setUserId(currentUser);
            paper.setTitle("Database smoke test");
            paper = papers.saveAndFlush(paper);

            Patent patent = new Patent();
            patent.setUserId(currentUser);
            patent.setName("Database smoke test");
            patent.setType("INVENTION");
            patent = patents.saveAndFlush(patent);

            ResearchProject project = new ResearchProject();
            project.setUserId(currentUser);
            project.setProjectName("Database smoke test");
            project = projects.saveAndFlush(project);

            assertTrue(users.findUserById(currentUser).isPresent());
            assertEquals(currentUser, papers.findById(paper.getId()).orElseThrow().getUserId());
            assertEquals(currentUser, patents.findById(patent.getId()).orElseThrow().getUserId());
            assertEquals(currentUser, projects.findById(project.getId()).orElseThrow().getUserId());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void researchTimeTablesPersistAndRemainScopedToTheUser() {
        ResearchTimeBlock block = new ResearchTimeBlock();
        block.setUserId(910002L); block.setDayOfWeek(1); block.setStartMinute(960); block.setEndMinute(1020);
        timeBlocks.saveAndFlush(block);
        ResearchTimeAllocation allocation = new ResearchTimeAllocation();
        allocation.setUserId(910002L); allocation.setProjectId(20L); allocation.setTaskId(30L);
        allocation.setPlannedDate(LocalDate.of(2026, 12, 7)); allocation.setMinutes(45);
        allocations.saveAndFlush(allocation);
        ResearchTimeEntry entry = new ResearchTimeEntry();
        entry.setUserId(910002L); entry.setProjectId(20L); entry.setTaskId(30L);
        entry.setWorkDate(LocalDate.of(2026, 12, 7)); entry.setMinutes(30);
        entries.saveAndFlush(entry);
        ResearchReminder reminder = new ResearchReminder();
        reminder.setUserId(910002L); reminder.setProjectId(20L); reminder.setTaskId(30L);
        reminder.setRemindAt(LocalDateTime.of(2026, 12, 7, 15, 0));
        reminders.saveAndFlush(reminder);
        assertEquals(1, timeBlocks.findByUserIdOrderByDayOfWeekAscStartMinuteAsc(910002L).size());
        assertEquals(1, allocations.findByUserIdAndPlannedDateBetweenOrderByPlannedDateAsc(910002L,
                LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 13)).size());
        assertEquals(1, entries.findByUserIdAndWorkDateBetweenOrderByWorkDateAsc(910002L,
                LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 13)).size());
        assertEquals(1, reminders.findByUserIdAndDismissedAtIsNullAndRemindAtLessThanEqualOrderByRemindAtAsc(
                910002L, LocalDateTime.of(2026, 12, 7, 15, 0)).size());
    }

    @Test
    void firstCheckInCompletionPersistsForTheLoginUser() {
        AcademicExploration profile = new AcademicExploration();
        profile.setUserId(910003L); profile.setGoal("EXPLORE"); profile.setExperience("NONE");
        profile.setWeeklyTime("ONE_TO_THREE"); profile.setUpdatedAt(LocalDateTime.now());
        profile.setCompletedAt(LocalDateTime.now());
        explorations.saveAndFlush(profile);
        assertNotNull(explorations.findById(910003L).orElseThrow().getCompletedAt());
        assertTrue(explorations.findById(910004L).isEmpty());
    }
}
