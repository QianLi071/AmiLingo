package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.enums.CompetitionStatus;
import com.amilingo.platform.module.contest.enums.RegistrationStatus;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
import com.amilingo.platform.module.contest.repository.ContestNotificationRepository;
import com.amilingo.platform.module.contest.repository.ContestRegistrationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 比赛前一天给已报名学生发送站内提醒。 */
@Component
public class ContestReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ContestReminderScheduler.class);
    private static final String REMINDER_TYPE = "COMPETITION_REMINDER";

    private final CompetitionRepository competitionRepository;
    private final ContestRegistrationRepository registrationRepository;
    private final ContestNotificationRepository notificationRepository;
    private final ContestNotificationService notificationService;

    public ContestReminderScheduler(CompetitionRepository competitionRepository,
                                    ContestRegistrationRepository registrationRepository,
                                    ContestNotificationRepository notificationRepository,
                                    ContestNotificationService notificationService) {
        this.competitionRepository = competitionRepository;
        this.registrationRepository = registrationRepository;
        this.notificationRepository = notificationRepository;
        this.notificationService = notificationService;
    }

    @Scheduled(cron = "${contest.reminder.cron:0 0 9 * * *}")
    @Transactional
    public void remindUpcomingCompetitions() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        LocalDateTime startOfToday = LocalDate.now().atStartOfDay();
        List<Competition> upcoming = competitionRepository.findByContestDateAndStatusIn(
                tomorrow, List.of(CompetitionStatus.PUBLISHED, CompetitionStatus.CLOSED));
        for (Competition competition : upcoming) {
            // 同一天重启或重复调度时不重复提醒。
            if (notificationRepository.existsByContestIdAndTypeAndCreatedAtAfter(
                    competition.getId(), REMINDER_TYPE, startOfToday)) {
                continue;
            }
            registrationRepository
                    .findByContestIdAndStatusOrderByCreatedAtAsc(
                            competition.getId(), RegistrationStatus.REGISTERED)
                    .forEach(registration -> notificationService.notify(
                            registration.getUserId(),
                            competition.getId(),
                            REMINDER_TYPE,
                            "\"" + competition.getTitle() + "\" takes place tomorrow. Please check the schedule."));
            log.info("Sent contest reminders for competition {}", competition.getId());
        }
    }
}