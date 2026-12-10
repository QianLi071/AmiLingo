package com.amilingo.platform.module.research.service;

import com.amilingo.platform.module.research.entity.AcademicExploration;
import com.amilingo.platform.module.research.repository.AcademicExplorationRepository;
import com.amilingo.platform.module.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Set;

@Service @RequiredArgsConstructor
public class AcademicOnboardingService {
    private final AcademicExplorationService exploration;
    private final AcademicDecisionService decisions;
    private final AcademicExplorationRepository profiles;
    private final UserRepository users;
    @Value("${academic.demo.enabled:false}") private boolean demoEnabled;
    @Value("${academic.demo.email:}") private String demoEmail;
    public record CompletionRequest(String goal, String interest, String experience, String weeklyTime, String focus) {}
    public record Status(boolean completed, LocalDateTime completedAt, boolean optional) {}

    public boolean isDemoUser(Long userId) {
        return demoEnabled && demoEmail != null && !demoEmail.isBlank()
                && users.findUserById(userId).map(u -> demoEmail.equalsIgnoreCase(u.getEmail())).orElse(false);
    }

    public Status status(Long userId) {
        boolean optional = isDemoUser(userId);
        return profiles.findById(userId).map(p -> new Status(p.getCompletedAt() != null, p.getCompletedAt(), optional))
                .orElse(new Status(false, null, optional));
    }

    @Transactional
    public Status complete(Long userId, CompletionRequest request) {
        if (request == null || !Set.of("GENERAL", "PAPER", "PATENT", "RESEARCH").contains(request.focus()))
            throw new IllegalArgumentException("Choose an academic path");
        AcademicExploration profile = exploration.save(userId,
                new AcademicExplorationService.ProfileRequest(request.goal(), request.interest(), request.experience(), request.weeklyTime()));
        decisions.save(userId, new AcademicDecisionService.DecisionRequest(request.focus(),
                request.interest() == null || request.interest().isBlank() ? "Academic exploration" : request.interest().trim(),
                "A pathway to explore after the check-in", null, null, "UNDECIDED"));
        if (profile.getCompletedAt() == null) profile.setCompletedAt(LocalDateTime.now());
        profiles.save(profile);
        return new Status(true, profile.getCompletedAt(), isDemoUser(userId));
    }
}
