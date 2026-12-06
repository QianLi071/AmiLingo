package com.amilingo.platform.module.career.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/** Result of one mock-interview turn: the interviewer's next line, or the final report. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MockInterviewTurnView(
        String phase,
        Persona persona,
        Plan plan,
        List<String> prepNotes,
        String message,
        Integer questionNumber,
        Integer totalQuestions,
        Boolean followUp,
        Report report
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Persona(String name, String title, String style) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Plan(String format, Integer totalQuestions, List<Competency> competencies) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Competency(String name, Integer weight) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Report(
            String title,
            Double score,
            String verdict,
            String verdictNote,
            String summary,
            Double adjustment,
            List<CompetencyScore> competencyScores,
            List<Point> strengths,
            List<Point> weaknesses,
            List<String> redFlags,
            List<Redo> redoAnswers,
            List<String> priorities,
            String rematch,
            String disclaimer
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CompetencyScore(String name, Integer weight, Double score, String note) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Point(String title, String evidence, String fix) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Redo(String question, String youSaid, String problem, String strongerAnswer) {
    }
}
