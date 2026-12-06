package com.amilingo.platform.module.research.service;

import com.amilingo.platform.module.research.entity.AcademicExploration;
import com.amilingo.platform.module.research.repository.ResearchTimeEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Real guidance and time data for the student's academic home. */
@Service @RequiredArgsConstructor
public class AcademicGuideHomeService {
    private final AcademicExplorationService exploration;
    private final AcademicAssistantService assistant;
    private final ResearchTimeService time;
    private final ResearchTimeEntryRepository entries;
    public record ActivityDay(LocalDate date, int minutes) {}
    public record Home(AcademicExploration profile, AcademicAssistantService.Recommendation recommendation,
                       ResearchTimeService.Week week, List<ActivityDay> activity) {}

    public Home home(Long userId) {
        LocalDate today = LocalDate.now();
        Map<LocalDate, Integer> byDay = new TreeMap<>();
        entries.findByUserIdAndWorkDateBetweenOrderByWorkDateAsc(userId, today.minusDays(364), today)
                .forEach(e -> byDay.merge(e.getWorkDate(), e.getMinutes(), Integer::sum));
        return new Home(exploration.profile(userId), assistant.recommend(userId), time.week(userId, today),
                byDay.entrySet().stream().map(e -> new ActivityDay(e.getKey(), e.getValue())).toList());
    }
}
