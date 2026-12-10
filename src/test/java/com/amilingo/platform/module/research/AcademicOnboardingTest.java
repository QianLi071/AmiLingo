package com.amilingo.platform.module.research;

import com.amilingo.platform.module.paper.service.AcademicSecurity;
import com.amilingo.platform.module.research.controller.AcademicExplorationController;
import com.amilingo.platform.module.research.controller.AcademicGuideHomeController;
import com.amilingo.platform.module.research.entity.AcademicExploration;
import com.amilingo.platform.module.research.repository.AcademicExplorationRepository;
import com.amilingo.platform.module.research.repository.ResearchTimeEntryRepository;
import com.amilingo.platform.module.research.entity.ResearchTimeEntry;
import com.amilingo.platform.module.user.entity.user.User;
import com.amilingo.platform.module.user.repository.UserRepository;
import org.springframework.test.util.ReflectionTestUtils;
import com.amilingo.platform.module.research.service.*;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AcademicOnboardingTest {
    @Test void incompleteStudentCannotEnterAcademicHome() throws Throwable {
        var profiles = mock(AcademicExplorationRepository.class);
        when(profiles.findById(7L)).thenReturn(Optional.empty());
        var security = mock(AcademicSecurity.class);
        when(security.currentUser()).thenReturn(7L);
        var gate = new AcademicOnboardingGate(security,
                new AcademicOnboardingService(mock(AcademicExplorationService.class), mock(AcademicDecisionService.class), profiles, mock(com.amilingo.platform.module.user.repository.UserRepository.class)));
        var call = mock(ProceedingJoinPoint.class);
        var signature = mock(MethodSignature.class);
        when(call.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(AcademicGuideHomeController.class.getMethod("home"));
        assertEquals(428, assertThrows(ResponseStatusException.class, () -> gate.requireCheckIn(call)).getStatusCode().value());
        verify(call, never()).proceed();
        when(signature.getMethod()).thenReturn(AcademicExplorationController.class.getMethod("status"));
        gate.requireCheckIn(call);
        verify(call).proceed();
        var profile = new AcademicExploration(); profile.setCompletedAt(LocalDateTime.now());
        when(profiles.findById(7L)).thenReturn(Optional.of(profile));
        when(signature.getMethod()).thenReturn(AcademicGuideHomeController.class.getMethod("home"));
        gate.requireCheckIn(call);
        verify(call, times(2)).proceed();
    }

    @Test void completionRequiresValidAnswersAndKeepsItsOriginalTimestamp() {
        var profiles = mock(AcademicExplorationRepository.class);
        var exploration = mock(AcademicExplorationService.class);
        var decisions = mock(AcademicDecisionService.class);
        var service = new AcademicOnboardingService(exploration, decisions, profiles, mock(com.amilingo.platform.module.user.repository.UserRepository.class));
        assertThrows(IllegalArgumentException.class, () -> service.complete(7L,
                new AcademicOnboardingService.CompletionRequest("EXPLORE", "", "NONE", "ONE_TO_THREE", "INVALID")));
        verifyNoInteractions(exploration, decisions);
        var profile = new AcademicExploration();
        when(exploration.save(eq(7L), any())).thenReturn(profile);
        var request = new AcademicOnboardingService.CompletionRequest("EXPLORE", "language", "NONE", "ONE_TO_THREE", "RESEARCH");
        assertTrue(service.complete(7L, request).completed());
        assertNotNull(profile.getCompletedAt());
        var completedAt = profile.getCompletedAt();
        service.complete(7L, request);
        assertEquals(completedAt, profile.getCompletedAt());
        verify(decisions, times(2)).save(eq(7L), any());
    }

    @Test void homeAggregatesOnlyTheSignedInStudentsRecordedTime() {
        var exploration = mock(AcademicExplorationService.class);
        var assistant = mock(AcademicAssistantService.class);
        var time = mock(ResearchTimeService.class);
        var entries = mock(ResearchTimeEntryRepository.class);
        LocalDate today = LocalDate.now();
        var a = new ResearchTimeEntry(); a.setWorkDate(today); a.setMinutes(25);
        var b = new ResearchTimeEntry(); b.setWorkDate(today); b.setMinutes(35);
        when(entries.findByUserIdAndWorkDateBetweenOrderByWorkDateAsc(7L, today.minusDays(364), today))
                .thenReturn(List.of(a, b));
        var home = new AcademicGuideHomeService(exploration, assistant, time, entries).home(7L);
        assertEquals(1, home.activity().size());
        assertEquals(60, home.activity().getFirst().minutes());
        verify(time).week(7L, today);
        verify(entries, times(1)).findByUserIdAndWorkDateBetweenOrderByWorkDateAsc(7L, today.minusDays(364), today);
    }

    @Test void onlyConfiguredDemoAccountMaySkipTheCheckIn() {
        var profiles=mock(AcademicExplorationRepository.class);
        var users=mock(UserRepository.class);
        var service=new AcademicOnboardingService(mock(AcademicExplorationService.class),mock(AcademicDecisionService.class),profiles,users);
        ReflectionTestUtils.setField(service,"demoEnabled",true);
        ReflectionTestUtils.setField(service,"demoEmail","demo@example.test");
        var demo=new User();demo.setId(7L);demo.setEmail("demo@example.test");
        var other=new User();other.setId(8L);other.setEmail("other@example.test");
        when(users.findUserById(7L)).thenReturn(Optional.of(demo));
        when(users.findUserById(8L)).thenReturn(Optional.of(other));
        assertTrue(service.status(7L).optional());
        assertFalse(service.status(8L).optional());
    }
}
