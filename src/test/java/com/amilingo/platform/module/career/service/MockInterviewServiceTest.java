package com.amilingo.platform.module.career.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.infra.ai.AiGateway;
import com.amilingo.platform.module.career.dto.request.MockInterviewTurnRequest;
import com.amilingo.platform.module.career.dto.request.MockInterviewTurnRequest.Message;
import com.amilingo.platform.module.career.dto.response.MockInterviewTurnView;
import com.amilingo.platform.module.career.dto.response.MockInterviewTurnView.Competency;
import com.amilingo.platform.module.career.dto.response.MockInterviewTurnView.CompetencyScore;
import com.amilingo.platform.module.career.dto.response.MockInterviewTurnView.Persona;
import com.amilingo.platform.module.career.dto.response.MockInterviewTurnView.Plan;
import com.amilingo.platform.module.career.dto.response.MockInterviewTurnView.Report;
import com.amilingo.platform.module.career.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MockInterviewServiceTest {

    @Mock
    private AiGateway aiGateway;

    @Mock
    private JobPostingRepository repository;

    private MockInterviewService service;

    @BeforeEach
    void setUp() {
        service = new MockInterviewService(aiGateway, repository);
    }

    @Test
    void startUsesSkillMasksCvAndNormalizesPlan() {
        when(aiGateway.chatJson(anyString(), anyString(), eq(MockInterviewTurnView.class))).thenReturn(new MockInterviewTurnView(
                "INTERVIEW", new Persona("Claire Martin", "Engineering Manager", "Direct"),
                new Plan("mixed", 99, List.of(new Competency("Backend skills", 3), new Competency("Communication", 1))),
                List.of("Read the CV"), "Hi, thanks for joining. Can you introduce yourself?", 1, 99, false, null));

        MockInterviewTurnView view = service.turn(request("START", "15", null, List.of(),
                "Jane Doe, jane@example.com, Java and Spring Boot projects"));

        ArgumentCaptor<String> system = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        verify(aiGateway).chatJson(system.capture(), user.capture(), eq(MockInterviewTurnView.class));
        assertTrue(system.getValue().contains("# Mock Interview"));
        assertTrue(system.getValue().contains("# Scoring"));
        assertTrue(system.getValue().contains("always use English"));
        assertFalse(user.getValue().contains("jane@example.com"));

        assertEquals(5, view.totalQuestions(), "15 minutes means 5 main questions, whatever the AI says");
        assertEquals(5, view.plan().totalQuestions());
        assertEquals(List.of(75, 25), view.plan().competencies().stream().map(Competency::weight).toList());
        assertEquals("Claire Martin", view.persona().name());
        assertNull(view.report());
    }

    @Test
    void scoringFollowsSkillRules() {
        List<CompetencyScore> scores = List.of(
                new CompetencyScore("A", 50, 7.0, ""), new CompetencyScore("B", 30, 6.0, ""), new CompetencyScore("C", 20, 5.9, ""));
        assertEquals(6.4, MockInterviewService.overallScore(scores, 0.0), "6.48 rounds down to 6.4");
        assertEquals(6.9, MockInterviewService.overallScore(scores, 0.5));
        assertEquals("Borderline", MockInterviewService.verdict(6.9));
        assertEquals("Hire", MockInterviewService.verdict(7.0));
        assertEquals("Strong hire", MockInterviewService.verdict(8.0));
        assertEquals("No hire", MockInterviewService.verdict(5.4));

        List<CompetencyScore> partial = List.of(new CompetencyScore("A", 60, 8.0, ""), new CompetencyScore("B", 40, null, ""));
        assertEquals(8.0, MockInterviewService.overallScore(partial, 0.0), "unassessed weight is spread over assessed lines");
        assertTrue(MockInterviewService.capApplies(List.of(new CompetencyScore("A", 20, 3.0, ""))));
        assertFalse(MockInterviewService.capApplies(List.of(new CompetencyScore("A", 15, 2.0, ""))));
    }

    @Test
    void reportVerdictIsCappedAndComputedInCode() {
        when(aiGateway.chatJson(anyString(), anyString(), eq(MockInterviewTurnView.class))).thenReturn(new MockInterviewTurnView(
                "REPORT", null, null, null, "Thanks, we'll be in touch.", 5, 5, false,
                new Report("Interview report", 9.9, "Strong hire", "Strong overall.", null, 2.0,
                        List.of(new CompetencyScore("Backend skills", 0, 10.0, "deep"), new CompetencyScore("Communication", 0, 3.0, "vague")),
                        List.of(), List.of(), List.of(), List.of(), List.of("Practise STAR"), "", null)));

        MockInterviewTurnView view = service.turn(request("ANSWER", "15", plan(), transcript(true), null));

        Report report = view.report();
        assertEquals("REPORT", view.phase());
        assertEquals(8.7, report.score(), "plan weights 75/25: 7.5 + 0.75 = 8.25, +0.5 (clamped) = 8.75, rounded down");
        assertEquals("Borderline", report.verdict(), "Communication (25%) scored 3, so the verdict is capped");
        assertTrue(report.verdictNote().contains("capped"));
        assertEquals(0.5, report.adjustment(), "adjustment is clamped to ±0.5");
    }

    @Test
    void answerRequiresCandidateMessageLast() {
        assertThrows(ApiException.class, () -> service.turn(request("ANSWER", "30", plan(), transcript(false), null)));
        assertThrows(ApiException.class, () -> service.turn(request("ANSWER", "30", null, List.of(), null)));
    }

    @Test
    void runawayInterviewIsForcedToReport() {
        List<Message> many = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            many.add(new Message("INTERVIEWER", "Question " + i, 1, i > 0));
            many.add(new Message("CANDIDATE", "Answer " + i, null, null));
        }
        when(aiGateway.chatJson(anyString(), anyString(), eq(MockInterviewTurnView.class))).thenReturn(new MockInterviewTurnView(
                "REPORT", null, null, null, "", 5, 5, false,
                new Report("r", null, null, "", null, 0.0, List.of(new CompetencyScore("Backend skills", 75, 5.0, "")),
                        List.of(), List.of(), List.of(), List.of(), List.of(), "", null)));

        service.turn(request("ANSWER", "15", plan(), many, null));

        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        verify(aiGateway).chatJson(anyString(), user.capture(), eq(MockInterviewTurnView.class));
        assertTrue(user.getValue().contains("Action: STOP"));
    }

    @Test
    void followUpLimitIsEnforced() {
        when(aiGateway.chatJson(anyString(), anyString(), eq(MockInterviewTurnView.class))).thenReturn(new MockInterviewTurnView(
                "INTERVIEW", null, null, null, "One more detail on that...", 2, 5, true, null));
        List<Message> messages = new ArrayList<>(List.of(
                new Message("INTERVIEWER", "Intro?", 1, false), new Message("CANDIDATE", "Hi", null, null),
                new Message("INTERVIEWER", "Design?", 2, false), new Message("CANDIDATE", "We made it", null, null),
                new Message("INTERVIEWER", "What did you do?", 2, true), new Message("CANDIDATE", "Not sure", null, null)));

        MockInterviewTurnView view = service.turn(request("ANSWER", "15", plan(), messages, null));

        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        verify(aiGateway).chatJson(anyString(), user.capture(), eq(MockInterviewTurnView.class));
        assertTrue(user.getValue().contains("you MUST ask main question 3"));
        assertFalse(view.followUp(), "15-minute interviews allow one follow-up per question");
        assertEquals(3, view.questionNumber());
    }

    @Test
    void stripsCountersSpeakerLabelsAndWeightSuffixes() {
        when(aiGateway.chatJson(anyString(), anyString(), eq(MockInterviewTurnView.class))).thenReturn(new MockInterviewTurnView(
                "INTERVIEW", null, null, null, "[3/5] [3/5] **Daniel:** Tell me about a bug you fixed.", 3, 5, false, null));
        MockInterviewTurnView view = service.turn(request("ANSWER", "15", plan(), transcript(true), null));
        assertEquals("Tell me about a bug you fixed.", view.message());
        assertEquals("Motivation and fit", MockInterviewService.cleanName("Motivation and fit (20%)"));

        when(aiGateway.chatJson(anyString(), anyString(), eq(MockInterviewTurnView.class))).thenReturn(new MockInterviewTurnView(
                "INTERVIEW", null, null, null, "Next question: why this role?", 3, 5, false, null));
        assertEquals("Next question: why this role?",
                service.turn(request("ANSWER", "15", plan(), transcript(true), null)).message(), "normal sentences are kept");
    }

    private static MockInterviewTurnRequest.Plan plan() {
        return new MockInterviewTurnRequest.Plan("mixed, 15 min", 5, List.of(
                new MockInterviewTurnRequest.Competency("Backend skills", 75),
                new MockInterviewTurnRequest.Competency("Communication", 25)));
    }

    private static List<Message> transcript(boolean endsWithCandidate) {
        List<Message> list = new ArrayList<>(List.of(
                new Message("INTERVIEWER", "Can you introduce yourself?", 1, false),
                new Message("CANDIDATE", "I am a CS student. Call me on 13812345678.", null, null)));
        if (!endsWithCandidate) {
            list.add(new Message("INTERVIEWER", "Why this role?", 2, false));
        }
        return list;
    }

    private static MockInterviewTurnRequest request(String action, String duration, MockInterviewTurnRequest.Plan plan,
                                                    List<Message> messages, String cv) {
        return new MockInterviewTurnRequest(action, "Backend Engineering Intern", "INTERN", "MIXED", duration, "NEUTRAL",
                null, null, null, cv, plan, messages);
    }
}
