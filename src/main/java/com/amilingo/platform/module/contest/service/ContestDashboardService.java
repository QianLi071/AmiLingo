package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.module.contest.dto.ContestDtos.DashboardCompetitionRow;
import com.amilingo.platform.module.contest.dto.ContestDtos.DashboardDeadline;
import com.amilingo.platform.module.contest.dto.ContestDtos.DashboardRegistrationRow;
import com.amilingo.platform.module.contest.dto.ContestDtos.DashboardView;
import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.entity.ContestRegistration;
import com.amilingo.platform.module.contest.enums.CompetitionStatus;
import com.amilingo.platform.module.contest.enums.ContestRole;
import com.amilingo.platform.module.contest.enums.RegistrationStatus;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
import com.amilingo.platform.module.contest.repository.ContestRegistrationRepository;
import com.amilingo.platform.module.contest.repository.ContestSubmissionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 竞赛区数据看板：学生参赛概览与老师报名漏斗。 */
@Service
public class ContestDashboardService {

    private static final int UPCOMING_LIMIT = 6;

    private final CompetitionRepository competitionRepository;
    private final ContestRegistrationRepository registrationRepository;
    private final ContestSubmissionRepository submissionRepository;
    private final CompetitionService competitionService;

    public ContestDashboardService(CompetitionRepository competitionRepository,
                                   ContestRegistrationRepository registrationRepository,
                                   ContestSubmissionRepository submissionRepository,
                                   CompetitionService competitionService) {
        this.competitionRepository = competitionRepository;
        this.registrationRepository = registrationRepository;
        this.submissionRepository = submissionRepository;
        this.competitionService = competitionService;
    }

    @Transactional(readOnly = true)
    public DashboardView dashboard(Long userId) {
        if (competitionService.roleOf(userId) == ContestRole.TEACHER) {
            return teacherDashboard(userId);
        }
        return studentDashboard(userId);
    }

    private DashboardView studentDashboard(Long userId) {
        List<ContestRegistration> registrations =
                registrationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        Map<Long, Competition> competitions = competitionRepository.findAllById(
                        registrations.stream().map(ContestRegistration::getContestId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(Competition::getId, competition -> competition));

        List<DashboardRegistrationRow> rows = registrations.stream()
                .map(registration -> {
                    Competition competition = competitions.get(registration.getContestId());
                    return new DashboardRegistrationRow(
                            String.valueOf(registration.getContestId()),
                            competition == null ? "Competition removed" : competition.getTitle(),
                            competition == null ? null : competition.getCategory(),
                            competition == null ? null : competition.getContestDate(),
                            competition == null ? null : competition.getRegistrationDeadline(),
                            registration.getStatus().name());
                })
                .toList();

        List<DashboardDeadline> upcoming = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (ContestRegistration registration : registrations) {
            if (registration.getStatus() == RegistrationStatus.CANCELLED) {
                continue;
            }
            Competition competition = competitions.get(registration.getContestId());
            if (competition == null || competition.getStatus() == CompetitionStatus.CANCELLED) {
                continue;
            }
            if (competition.getRegistrationDeadline() != null
                    && !competition.getRegistrationDeadline().isBefore(today)) {
                upcoming.add(new DashboardDeadline(
                        String.valueOf(competition.getId()), competition.getTitle(),
                        competition.getRegistrationDeadline(), "REGISTRATION"));
            }
            if (competition.getContestDate() != null
                    && !competition.getContestDate().isBefore(today)) {
                upcoming.add(new DashboardDeadline(
                        String.valueOf(competition.getId()), competition.getTitle(),
                        competition.getContestDate(), "CONTEST"));
            }
        }
        upcoming.sort(Comparator.comparing(DashboardDeadline::date));
        List<DashboardDeadline> limitedUpcoming = upcoming.stream().limit(UPCOMING_LIMIT).toList();

        long active = count(registrations, RegistrationStatus.REGISTERED);
        long pending = count(registrations, RegistrationStatus.PENDING);
        long waitlist = count(registrations, RegistrationStatus.WAITLIST);
        return new DashboardView(
                ContestRole.STUDENT.name(),
                active,
                pending,
                waitlist,
                0,
                0,
                submissionRepository.findByUserIdOrderBySubmittedAtDesc(userId).size(),
                List.of(),
                rows,
                limitedUpcoming);
    }

    private DashboardView teacherDashboard(Long userId) {
        List<Competition> competitions =
                competitionRepository.findByCreatedByOrderByCreatedAtDesc(userId);
        List<DashboardCompetitionRow> rows = new ArrayList<>();
        long totalRegistered = 0;
        long totalWaitlist = 0;
        long totalPending = 0;
        List<DashboardDeadline> upcoming = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (Competition competition : competitions) {
            long registered = registrationRepository.countByContestIdAndStatus(
                    competition.getId(), RegistrationStatus.REGISTERED);
            long waitlist = registrationRepository.countByContestIdAndStatus(
                    competition.getId(), RegistrationStatus.WAITLIST);
            long pending = registrationRepository.countByContestIdAndStatus(
                    competition.getId(), RegistrationStatus.PENDING);
            totalRegistered += registered;
            totalWaitlist += waitlist;
            totalPending += pending;
            int fillPercent = competition.getCapacity() == null || competition.getCapacity() <= 0
                    ? 0
                    : (int) Math.min(100, Math.round(registered * 100.0 / competition.getCapacity()));
            rows.add(new DashboardCompetitionRow(
                    String.valueOf(competition.getId()),
                    competition.getTitle(),
                    competition.getStatus().name(),
                    competition.getContestDate(),
                    competition.getRegistrationDeadline(),
                    registered,
                    waitlist,
                    pending,
                    competition.getCapacity(),
                    fillPercent));

            if (competition.getStatus() != CompetitionStatus.CANCELLED) {
                if (competition.getRegistrationDeadline() != null
                        && !competition.getRegistrationDeadline().isBefore(today)) {
                    upcoming.add(new DashboardDeadline(
                            String.valueOf(competition.getId()), competition.getTitle(),
                            competition.getRegistrationDeadline(), "REGISTRATION"));
                }
                if (competition.getContestDate() != null
                        && !competition.getContestDate().isBefore(today)) {
                    upcoming.add(new DashboardDeadline(
                            String.valueOf(competition.getId()), competition.getTitle(),
                            competition.getContestDate(), "CONTEST"));
                }
            }
        }
        upcoming.sort(Comparator.comparing(DashboardDeadline::date));

        List<Long> competitionIds = competitions.stream().map(Competition::getId).toList();
        long submissions = competitionIds.isEmpty()
                ? 0
                : submissionRepository.countByContestIdIn(competitionIds);
        long totalContestants = totalRegistered + totalWaitlist + totalPending;

        return new DashboardView(
                ContestRole.TEACHER.name(),
                totalRegistered,
                totalPending,
                totalWaitlist,
                competitions.size(),
                totalContestants,
                submissions,
                rows,
                List.of(),
                upcoming.stream().limit(UPCOMING_LIMIT).toList());
    }

    private long count(List<ContestRegistration> registrations, RegistrationStatus status) {
        return registrations.stream()
                .filter(registration -> registration.getStatus() == status)
                .count();
    }
}