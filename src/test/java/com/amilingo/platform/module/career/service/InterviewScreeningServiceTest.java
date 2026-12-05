package com.amilingo.platform.module.career.service;

import com.amilingo.platform.infra.ai.AiGateway;
import com.amilingo.platform.module.career.dto.request.InterviewScreeningRequest;
import com.amilingo.platform.module.career.dto.response.InterviewScreeningView;
import com.amilingo.platform.module.career.dto.response.InterviewScreeningView.Signal;
import com.amilingo.platform.module.career.enums.JobRegion;
import com.amilingo.platform.module.career.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InterviewScreeningServiceTest {

    @Mock
    private AiGateway aiGateway;

    @Mock
    private JobPostingRepository repository;

    private InterviewScreeningService service;

    @BeforeEach
    void setUp() {
        service = new InterviewScreeningService(aiGateway, repository);
    }

    @Test
    void smallTeamInResidentialFlatIsDealbreakerEvenIfAiDisagrees() {
        when(aiGateway.chatJson(anyString(), anyString(), eq(InterviewScreeningView.class)))
                .thenReturn(ai("WORTH_INTERVIEWING", List.of()));

        InterviewScreeningView view = service.screen(request(12, true, null, null, null, null));

        assertEquals("RISK_DETECTED", view.verdict());
        assertEquals("A5", view.signals().getFirst().id());
        assertEquals("DEALBREAKER", view.signals().getFirst().severity());
        assertTrue(view.headline().contains("Do not spend time on this interview"), "dealbreaker headline comes from the rules");
    }

    @Test
    void registryRulesUseSkillThresholds() {
        List<Signal> signals = InterviewScreeningService.detectFromFields(
                request(60, false, new BigDecimal("10000000"), new BigDecimal("500000"), 4, 6), JobRegion.MAINLAND_CHINA);
        List<String> ids = signals.stream().map(Signal::id).toList();

        assertTrue(ids.contains("B1"), "paid-in 5% of registered");
        assertTrue(ids.contains("B3"), "4 insured for 60 staff");
        assertTrue(ids.contains("B4"), "6 lawsuits");
        assertFalse(ids.contains("B2"), "registered capital is not small");
        assertEquals("RISK_DETECTED", InterviewScreeningService.verdict(signals));
        assertTrue(InterviewScreeningService.shouldSkip(signals), "three or more major signals");
    }

    @Test
    void registryRulesSkippedOutsideMainland() {
        List<Signal> signals = InterviewScreeningService.detectFromFields(
                request(60, false, new BigDecimal("50000"), BigDecimal.ZERO, 0, 9), JobRegion.HONG_KONG);
        assertTrue(signals.stream().noneMatch(s -> s.id().startsWith("B")));
    }

    @Test
    void keepsOnlyCatalogueSignalsFromAiAndMasksContacts() {
        when(aiGateway.chatJson(anyString(), anyString(), eq(InterviewScreeningView.class)))
                .thenReturn(ai("VERIFY_FIRST", List.of(
                        new Signal("E2", null, null, "HR asked to move to WeChat [PHONE_1]", "Avoids the platform"),
                        new Signal("Z9", null, null, "made up", "not in catalogue"),
                        new Signal("A5", null, null, "AI cannot raise dealbreakers", ""))));

        InterviewScreeningRequest request = new InterviewScreeningRequest("Example Tech", null, JobRegion.MAINLAND_CHINA,
                150, null, false, null, true, null, null, null, null, null, null, null,
                "Marketing Specialist", null, null, null, null, "Add me on WeChat: 13812345678", null, null);
        InterviewScreeningView view = service.screen(request);

        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> system = ArgumentCaptor.forClass(String.class);
        verify(aiGateway).chatJson(system.capture(), user.capture(), eq(InterviewScreeningView.class));
        assertTrue(system.getValue().contains("# /interview-screening"));
        assertFalse(user.getValue().contains("13812345678"));

        assertEquals(List.of("E2"), view.signals().stream().map(Signal::id).toList());
        assertEquals("MAJOR", view.signals().getFirst().severity(), "severity comes from the catalogue, not the AI");
        assertTrue(view.signals().getFirst().evidence().contains("13812345678"), "placeholder restored");
        assertEquals("RISK_DETECTED", view.verdict(), "a single conflict is enough");
        assertTrue(view.headline().contains("1 of our rules"));
    }

    @Test
    void aiCannotOverruleFilledFormFields() {
        when(aiGateway.chatJson(anyString(), anyString(), eq(InterviewScreeningView.class)))
                .thenReturn(ai("RISK_DETECTED", List.of(new Signal("B2", null, null, "Registered capital looks small", ""))));
        InterviewScreeningView view = service.screen(request(60, false, new BigDecimal("10000000"), null, null, null));
        assertTrue(view.signals().stream().noneMatch(s -> s.id().equals("B2")), "B2 is decided by the registered capital field");
        assertEquals("NO_RISK_FOUND", view.verdict());
    }

    @Test
    void noConflictMeansNoRiskFoundAndEmptyInputIsRejected() {
        when(aiGateway.chatJson(anyString(), anyString(), eq(InterviewScreeningView.class)))
                .thenReturn(ai("WORTH_INTERVIEWING", List.of()));
        InterviewScreeningView view = service.screen(new InterviewScreeningRequest("Unknown Co", null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null));
        assertEquals("NO_RISK_FOUND", view.verdict());
        assertThrows(com.amilingo.platform.common.exceptions.ApiException.class, () -> service.screen(new InterviewScreeningRequest(null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null)));
    }

    private static InterviewScreeningRequest request(Integer headcount, Boolean residential, BigDecimal registered,
                                                     BigDecimal paidIn, Integer insured, Integer lawsuits) {
        return new InterviewScreeningRequest("Example Tech", null, JobRegion.MAINLAND_CHINA,
                headcount, "Room 1203, Block 5, Sunshine Residences", residential, false, true,
                registered, paidIn, insured, null, lawsuits, null, null,
                null, null, null, null, null, null, null, null);
    }

    private static InterviewScreeningView ai(String verdict, List<Signal> signals) {
        return new InterviewScreeningView(verdict, "AI headline", "AI summary", signals,
                List.of("Check insured employees on Tianyancha."), List.of("What is the salary structure?"),
                List.of("Never pay any fee."), null, null);
    }
}
