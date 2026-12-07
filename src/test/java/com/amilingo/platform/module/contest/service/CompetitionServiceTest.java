package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.entity.ContestProfile;
import com.amilingo.platform.module.contest.enums.ContestRole;
import com.amilingo.platform.module.contest.enums.RegistrationStatus;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
    private UserRepository userRepository;
    @Mock
    private ContestAiService aiService;

    private AutoCloseable mocks;
    private CompetitionService serviceWithSwitchOff;
    private CompetitionService serviceWithSwitchOn;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        serviceWithSwitchOff = new CompetitionService(
                profileRepository, competitionRepository, registrationRepository, userRepository, aiService, false);
        serviceWithSwitchOn = new CompetitionService(
                profileRepository, competitionRepository, registrationRepository, userRepository, aiService, true);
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
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.STUDENT)));
        when(profileRepository.save(org.mockito.ArgumentMatchers.any(ContestProfile.class)))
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
                .registrationDeadline(LocalDate.now().minusDays(1))
                .build();
        when(competitionRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(expired));

        ApiException exception = assertThrows(ApiException.class,
                () -> serviceWithSwitchOff.register(1L, 9L));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void registerRejectedWhenCapacityFull() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.STUDENT)));
        Competition full = Competition.builder()
                .id(9L)
                .title("Full competition")
                .capacity(1)
                .registrationDeadline(LocalDate.now().plusDays(1))
                .build();
        when(competitionRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(full));
        when(registrationRepository.findByContestIdAndUserId(9L, 1L)).thenReturn(Optional.empty());
        when(registrationRepository.countByContestIdAndStatus(9L, RegistrationStatus.REGISTERED))
                .thenReturn(1L);

        ApiException exception = assertThrows(ApiException.class,
                () -> serviceWithSwitchOff.register(1L, 9L));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void teacherCannotCancelRegistration() {
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile(ContestRole.TEACHER)));

        ApiException exception = assertThrows(ApiException.class,
                () -> serviceWithSwitchOff.cancelRegistration(1L, 9L));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        verifyNoInteractions(competitionRepository);
    }

    private ContestProfile profile(ContestRole role) {
        return ContestProfile.builder().userId(1L).role(role).build();
    }
}