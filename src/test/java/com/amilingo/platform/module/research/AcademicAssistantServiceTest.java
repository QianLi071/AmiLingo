package com.amilingo.platform.module.research;

import com.amilingo.platform.infra.ai.AiGateway;
import com.amilingo.platform.module.research.entity.AcademicExploration;
import com.amilingo.platform.module.research.repository.AcademicDecisionRecordRepository;
import com.amilingo.platform.module.research.repository.AcademicExplorationRepository;
import com.amilingo.platform.module.research.service.AcademicAssistantService;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AcademicAssistantServiceTest {
    AcademicExplorationRepository profiles = mock(AcademicExplorationRepository.class);
    AcademicDecisionRecordRepository decisions = mock(AcademicDecisionRecordRepository.class);
    AiGateway ai = mock(AiGateway.class);
    AcademicAssistantService service = new AcademicAssistantService(profiles, decisions, ai);

    private AcademicExploration profile(String goal, String experience, String time) {
        AcademicExploration p = new AcademicExploration();
        p.setUserId(7L); p.setGoal(goal); p.setExperience(experience); p.setWeeklyTime(time);
        when(profiles.findById(7L)).thenReturn(Optional.of(p));
        when(decisions.findByUserIdOrderByUpdatedAtDesc(7L)).thenReturn(List.of());
        return p;
    }
    @Test void givesSmallStepToNewStudent() {
        profile("EXPLORE", "NONE", "ONE_TO_THREE");
        assertEquals("TRY_TASK", service.recommend(7L).code());
    }
    @Test void pauseDoesNotCallAi() {
        profile("PAUSE", "NONE", "NONE");
        assertEquals("PAUSE", service.recommend(7L).code());
        verifyNoInteractions(ai);
    }
    @Test void fallsBackWhenModelIsUnavailable() {
        profile("EXPLORE", "NONE", "ONE_TO_THREE");
        when(ai.chat(anyString(), anyString())).thenThrow(new UnsupportedOperationException());
        assertEquals("GUIDED", service.ask(7L, "How should I start?").source());
    }
    @Test void requiresCheckInAndLimitsQuestion() {
        when(profiles.findById(7L)).thenReturn(Optional.empty());
        assertThrows(IllegalStateException.class, () -> service.ask(7L, "What now?"));
        assertThrows(IllegalArgumentException.class, () -> service.ask(7L, " "));
    }
}
