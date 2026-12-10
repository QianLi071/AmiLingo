package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.dto.ContestDtos.ExamEventRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.ExamEventView;
import com.amilingo.platform.module.contest.dto.ContestDtos.SeatSubscriptionView;
import com.amilingo.platform.module.contest.entity.ExamEvent;
import com.amilingo.platform.module.contest.entity.SeatSubscription;
import com.amilingo.platform.module.contest.enums.ContestRole;
import com.amilingo.platform.module.contest.repository.ExamEventRepository;
import com.amilingo.platform.module.contest.repository.SeatSubscriptionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 考试场次与考位订阅服务。 */
@Service
public class ContestService {

    private final ExamEventRepository examEventRepository;
    private final SeatSubscriptionRepository seatSubscriptionRepository;
    private final CompetitionService competitionService;

    public ContestService(ExamEventRepository examEventRepository,
                          SeatSubscriptionRepository seatSubscriptionRepository,
                          CompetitionService competitionService) {
        this.examEventRepository = examEventRepository;
        this.seatSubscriptionRepository = seatSubscriptionRepository;
        this.competitionService = competitionService;
    }

    @Transactional(readOnly = true)
    public List<ExamEventView> listEvents() {
        return examEventRepository.findAllByOrderByTestDateAsc().stream()
                .map(this::toEventView)
                .toList();
    }

    @Transactional(readOnly = true)
    public ExamEvent getEvent(Long id) {
        return examEventRepository.findById(id).orElse(null);
    }

    /** 只有老师可以维护考试场次。 */
    @Transactional
    public ExamEventView saveEvent(Long userId, ExamEventRequest request) {
        if (competitionService.roleOf(userId) != ContestRole.TEACHER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only teachers can manage exam sessions.");
        }
        ExamEvent event = ExamEvent.builder()
                .name(request.name().trim())
                .examType(request.examType().trim())
                .region(request.region())
                .testDate(request.testDate())
                .registrationDeadline(request.registrationDeadline())
                .seatsTotal(request.seatsTotal())
                .seatsLeft(request.seatsLeft())
                .status(request.status() == null || request.status().isBlank()
                        ? "OPEN" : request.status().trim())
                .build();
        return toEventView(examEventRepository.save(event));
    }

    @Transactional
    public SeatSubscriptionView subscribe(Long userId, Long eventId) {
        if (eventId == null || examEventRepository.findById(eventId).isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Exam event not found: " + eventId);
        }
        SeatSubscription subscription = seatSubscriptionRepository
                .findByUserIdAndEventId(userId, eventId)
                .orElseGet(() -> SeatSubscription.builder()
                        .userId(userId)
                        .eventId(eventId)
                        .build());
        subscription.setActive(true);
        return toSubscriptionView(seatSubscriptionRepository.save(subscription));
    }

    @Transactional(readOnly = true)
    public List<SeatSubscriptionView> mySubscriptions(Long userId) {
        return seatSubscriptionRepository.findByUserId(userId).stream()
                .map(this::toSubscriptionView)
                .toList();
    }

    @Transactional
    public void unsubscribe(Long userId, Long subscriptionId) {
        SeatSubscription subscription = seatSubscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Subscription not found: " + subscriptionId));
        if (!userId.equals(subscription.getUserId())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "This subscription does not belong to the current user.");
        }
        subscription.setActive(false);
        seatSubscriptionRepository.save(subscription);
    }

    /**
     * 生成即将放完考位的提醒（只读）：
     * 剩余座位 > 0 且（剩余座位 <= 总座位 10% 或 <= 5）时提醒；同一 eventId 只生成一条。
     */
    @Transactional(readOnly = true)
    public List<String> listDueReminders() {
        List<String> reminders = new ArrayList<>();
        Set<Long> remindedEventIds = new HashSet<>();
        for (SeatSubscription subscription : seatSubscriptionRepository.findByActiveTrue()) {
            Long eventId = subscription.getEventId();
            if (!remindedEventIds.add(eventId)) {
                continue;
            }
            ExamEvent event = examEventRepository.findById(eventId).orElse(null);
            if (event == null || event.getSeatsLeft() == null || event.getSeatsLeft() <= 0) {
                continue;
            }
            int seatsLeft = event.getSeatsLeft();
            boolean lowSeats = seatsLeft <= 5
                    || (event.getSeatsTotal() != null && seatsLeft <= event.getSeatsTotal() * 0.1);
            if (lowSeats) {
                reminders.add("[Low seats] " + event.getName() + " (" + event.getRegion()
                        + ") has only " + seatsLeft + " seats left. Registration deadline: "
                        + event.getRegistrationDeadline() + ". Please register soon.");
            }
        }
        return reminders;
    }

    private ExamEventView toEventView(ExamEvent event) {
        return new ExamEventView(
                event.getId(),
                event.getName(),
                event.getExamType(),
                event.getRegion(),
                event.getTestDate(),
                event.getRegistrationDeadline(),
                event.getSeatsTotal(),
                event.getSeatsLeft(),
                event.getStatus());
    }

    private SeatSubscriptionView toSubscriptionView(SeatSubscription subscription) {
        return new SeatSubscriptionView(
                subscription.getId(),
                subscription.getEventId(),
                Boolean.TRUE.equals(subscription.getActive()),
                subscription.getCreatedAt());
    }
}