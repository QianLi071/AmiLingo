package com.amilingo.platform.module.paper;

import com.amilingo.platform.common.config.security.AuthenticatedUser;
import com.amilingo.platform.module.paper.entity.Paper;
import com.amilingo.platform.module.paper.repository.PaperRepository;
import com.amilingo.platform.common.config.security.SecurityUtil;
import com.amilingo.platform.module.patent.entity.Patent;
import com.amilingo.platform.module.patent.repository.PatentRepository;
import com.amilingo.platform.module.research.entity.ResearchProject;
import com.amilingo.platform.module.research.repository.ResearchProjectRepository;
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

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan(basePackages = "com.amilingo.platform")
    @EnableJpaRepositories(basePackages = "com.amilingo.platform.module",
            includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                    classes = {UserRepository.class, PaperRepository.class,
                            PatentRepository.class, ResearchProjectRepository.class}))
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
}
