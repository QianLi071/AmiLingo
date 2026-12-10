package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.entity.ContestProfile;
import com.amilingo.platform.module.contest.entity.ContestRegistration;
import com.amilingo.platform.module.contest.enums.CompetitionStatus;
import com.amilingo.platform.module.contest.enums.ContestRole;
import com.amilingo.platform.module.contest.enums.RegistrationStatus;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
import com.amilingo.platform.module.contest.repository.ContestArticleVersionRepository;
import com.amilingo.platform.module.contest.repository.ContestProfileRepository;
import com.amilingo.platform.module.contest.repository.ContestRegistrationRepository;
import com.amilingo.platform.module.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 竞赛区权限与报名规则的单元测试。 */
class CompetitionServiceTest {

    @Mock
    private ContestProfileRepository profileRepository;
    @Mock
    private CompetitionRepository competitionRepository;
    @Mock
    private ContestRegistrationRepository registrationRepository;
    @Mock
    private ContestArticleVersionRepository versionRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ContestAiService aiService;
    @Mock
    private ContestNotificationService notificationService;
    @Mock
    private ContestRateLimiter rateLimiter;
    @Mock
    private ContestAuditService auditService;

    private AutoCloseable mocks;
    private CompetitionService serviceWithSwitchOff;
    private CompetitionService serviceWithSwitchOn;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        serviceWithSwitchOff = new CompetitionService(
                profileRepository, competitionRepository, registrationRepository, versionRepository,
                userRepository, aiService, notificationService, rateLimiter, auditService, "", false);
        serviceWithSwitchOn = new CompetitionService(
                profileRepository, competitionRepository, registrationRepository, versionRepository,
                userRepository, aiService, notificationService, rateLimiter, auditService, "", true);
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    @Test
    void updateProfileRejectedWhenRoleSwitchDisabled() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.STUDENT)));

        ApiException exception = assertThrows(ApiException.class,
                () -> serviceWithSwitchOff.updateProfile(1L, ContestRole.TEACHER));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
    }

    @Test
    void updateProfileAllowedWhenRoleSwitchEnabled() {
        when(profileRepository.findByUserId(1L)).thenReturn(
                Optional.of(profile(ContestRole.STUDENT)),
                Optional.of(profile(ContestRole.TEACHER)));
        when(profileRepository.save(any(ContestProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var view = serviceWithSwitchOn.updateProfile(1L, ContestRole.TEACHER);

        assertEquals("TEACHER", view.role());
        assertEquals(true, view.roleSwitchEnabled());
    }

    @Test
    void registerRejectedAfterDeadline() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.STUDENT)));
        Competition expired = Competition.builder()
                .id(9L)
                .title("Closed competition")
                .status(CompetitionStatus.PUBLISHED)
                .registrationDeadline(LocalDate.now().minusDays(1))
                .build();
        when(competitionRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(expired));

        ApiException exception = assertThrows(ApiException.class,
                () -> serviceWithSwitchOff.register(1L, 9L));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void registerGoesToWaitlistWhenCapacityFull() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.STUDENT)));
        Competition full = Competition.builder()
                .id(9L)
                .title("Full competition")
                .status(CompetitionStatus.PUBLISHED)
                .capacity(1)
                .registrationDeadline(LocalDate.now().plusDays(1))
                .build();
        when(competitionRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(full));
        when(registrationRepository.findByContestIdAndUserId(9L, 1L)).thenReturn(Optional.empty());
        when(registrationRepository.countByContestIdAndStatus(9L, RegistrationStatus.REGISTERED))
                .thenReturn(1L);
        when(registrationRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var view = serviceWithSwitchOff.register(1L, 9L);

        assertEquals("WAITLIST", view.status());
    }

    @Test
    void registerWithApprovalCreatesPendingRequest() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.STUDENT)));
        Competition approvalRequired = Competition.builder()
                .id(9L)
                .title("Approval competition")
                .status(CompetitionStatus.PUBLISHED)
                .capacity(10)
                .requiresApproval(true)
                .registrationDeadline(LocalDate.now().plusDays(1))
                .build();
        when(competitionRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(approvalRequired));
        when(registrationRepository.findByContestIdAndUserId(9L, 1L)).thenReturn(Optional.empty());
        when(registrationRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var view = serviceWithSwitchOff.register(1L, 9L);

        assertEquals("PENDING", view.status());
        verify(rateLimiter).check(1L, "register");
    }

    @Test
    void approvingPendingRegistrationMovesToRegistered() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.TEACHER)));
        Competition competition = Competition.builder()
                .id(9L)
                .title("Approval competition")
                .status(CompetitionStatus.PUBLISHED)
                .capacity(10)
                .requiresApproval(true)
                .createdBy(1L)
                .build();
        ContestRegistration pending = ContestRegistration.builder()
                .id(2L).contestId(9L).userId(2L).status(RegistrationStatus.PENDING).build();
        when(competitionRepository.findById(9L)).thenReturn(Optional.of(competition));
        when(registrationRepository.findByContestIdAndUserId(9L, 2L)).thenReturn(Optional.of(pending));
        when(registrationRepository.countByContestIdAndStatus(9L, RegistrationStatus.REGISTERED))
                .thenReturn(0L);
        when(registrationRepository.save(any(ContestRegistration.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var view = serviceWithSwitchOn.approveRegistration(1L, 9L, 2L);

        assertEquals("REGISTERED", view.status());
        verify(notificationService).notify(eq(2L), eq(9L), eq("REGISTRATION_APPROVED"), anyString());
    }

    @Test
    void teacherCannotCancelRegistration() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.TEACHER)));

        ApiException exception = assertThrows(ApiException.class,
                () -> serviceWithSwitchOn.cancelRegistration(1L, 9L));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        verifyNoInteractions(competitionRepository);
    }

    @Test
    void draftCompetitionIsHiddenFromPublicList() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.STUDENT)));
        when(registrationRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of());
        Competition draft = Competition.builder()
                .id(9L)
                .title("Draft competition")
                .status(CompetitionStatus.DRAFT)
                .build();
        when(competitionRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(draft));

        assertEquals(0, serviceWithSwitchOff.listCompetitions(1L).size());
    }

    @Test
    void publishingDraftMakesItVisible() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.TEACHER)));
        Competition draft = Competition.builder()
                .id(9L)
                .title("Draft competition")
                .status(CompetitionStatus.DRAFT)
                .createdBy(1L)
                .build();
        when(competitionRepository.findById(9L)).thenReturn(Optional.of(draft));
        when(competitionRepository.save(any(Competition.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(registrationRepository.findByContestIdAndUserId(9L, 1L)).thenReturn(Optional.empty());

        var view = serviceWithSwitchOn.publishCompetition(1L, 9L);

        assertEquals("PUBLISHED", view.status());
    }

    @Test
    void cancellingRegistrationPromotesFirstWaitlistedStudent() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.STUDENT)));
        Competition competition = Competition.builder()
                .id(9L)
                .title("Full competition")
                .status(CompetitionStatus.PUBLISHED)
                .capacity(1)
                .registrationDeadline(LocalDate.now().plusDays(1))
                .createdBy(99L)
                .build();
        when(competitionRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(competition));
        ContestRegistration mine = ContestRegistration.builder()
                .id(1L).contestId(9L).userId(1L).status(RegistrationStatus.REGISTERED).build();
        ContestRegistration waiting = ContestRegistration.builder()
                .id(2L).contestId(9L).userId(2L).status(RegistrationStatus.WAITLIST).build();
        when(registrationRepository.findByContestIdAndUserId(9L, 1L)).thenReturn(Optional.of(mine));
        when(registrationRepository.countByContestIdAndStatus(9L, RegistrationStatus.REGISTERED))
                .thenReturn(0L);
        when(registrationRepository.findByContestIdAndStatusOrderByCreatedAtAsc(
                9L, RegistrationStatus.WAITLIST)).thenReturn(List.of(waiting));
        when(registrationRepository.save(any(ContestRegistration.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(registrationRepository.saveAll(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var view = serviceWithSwitchOff.cancelRegistration(1L, 9L);

        assertEquals("CANCELLED", view.status());
        assertEquals(RegistrationStatus.REGISTERED, waiting.getStatus());
        verify(notificationService).notify(eq(2L), eq(9L), eq("PROMOTED"), anyString());
    }

    @Test
    void waitlistPromotionFillsEveryFreedSlot() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.STUDENT)));
        Competition competition = Competition.builder()
                .id(9L)
                .title("Large competition")
                .status(CompetitionStatus.PUBLISHED)
                .capacity(3)
                .registrationDeadline(LocalDate.now().plusDays(1))
                .createdBy(99L)
                .build();
        when(competitionRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(competition));
        ContestRegistration mine = ContestRegistration.builder()
                .id(1L).contestId(9L).userId(1L).status(RegistrationStatus.REGISTERED).build();
        ContestRegistration first = ContestRegistration.builder()
                .id(2L).contestId(9L).userId(2L).status(RegistrationStatus.WAITLIST).build();
        ContestRegistration second = ContestRegistration.builder()
                .id(3L).contestId(9L).userId(3L).status(RegistrationStatus.WAITLIST).build();
        when(registrationRepository.findByContestIdAndUserId(9L, 1L)).thenReturn(Optional.of(mine));
        when(registrationRepository.countByContestIdAndStatus(9L, RegistrationStatus.REGISTERED))
                .thenReturn(0L);
        when(registrationRepository.findByContestIdAndStatusOrderByCreatedAtAsc(
                9L, RegistrationStatus.WAITLIST)).thenReturn(List.of(first, second));
        when(registrationRepository.save(any(ContestRegistration.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(registrationRepository.saveAll(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        serviceWithSwitchOff.cancelRegistration(1L, 9L);

        assertEquals(RegistrationStatus.REGISTERED, first.getStatus());
        assertEquals(RegistrationStatus.REGISTERED, second.getStatus());
    }

    @Test
    void searchCompetitionsUsesDatabasePaging() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.STUDENT)));
        when(registrationRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of());
        Competition speech = Competition.builder()
                .id(1L).title("English Speech Contest").category("Speech")
                .status(CompetitionStatus.PUBLISHED).createdBy(99L).build();
        when(competitionRepository.searchVisible(
                any(), any(), any(), any(), any(LocalDate.class), anyInt(), anyLong()))
                .thenReturn(List.of(speech));
        when(competitionRepository.countVisible(any(), any(), any(), any(LocalDate.class)))
                .thenReturn(1L);
        when(competitionRepository.findVisibleCategories(any())).thenReturn(List.of("Speech"));

        var page = serviceWithSwitchOff.searchCompetitions(
                1L, "speech", "ALL", "ALL", "newest", 0, 9);

        assertEquals(1, page.total());
        assertEquals("English Speech Contest", page.items().get(0).title());
    }

    @Test
    void endedIsDerivedFromCompetitionDate() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.STUDENT)));
        Competition past = Competition.builder()
                .id(9L)
                .title("Past competition")
                .status(CompetitionStatus.PUBLISHED)
                .contestDate(LocalDate.now().minusDays(1))
                .createdBy(99L)
                .build();
        when(competitionRepository.findById(9L)).thenReturn(Optional.of(past));
        when(registrationRepository.findByContestIdAndUserId(9L, 1L)).thenReturn(Optional.empty());

        var view = serviceWithSwitchOff.competition(1L, 9L);

        assertTrue(view.ended());
    }

    @Test
    void csvCellNeutralisesFormulaPrefix() {
        assertEquals("\"'=SUM(A1:A2)\"", serviceWithSwitchOff.csvCell("=SUM(A1:A2)"));
        assertEquals("\"'+123\"", serviceWithSwitchOff.csvCell("+123"));
        assertEquals("\"Alice\"", serviceWithSwitchOff.csvCell("Alice"));
    }

    private ContestProfile profile(ContestRole role) {
        return ContestProfile.builder().userId(1L).role(role).build();
    }
}