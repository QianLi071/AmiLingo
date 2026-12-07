package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiModelView;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiReportRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiReportView;
import com.amilingo.platform.module.contest.dto.ContestDtos.CompetitionRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.CompetitionView;
import com.amilingo.platform.module.contest.dto.ContestDtos.ContestantView;
import com.amilingo.platform.module.contest.dto.ContestDtos.ProfileView;
import com.amilingo.platform.module.contest.dto.ContestDtos.RegistrationView;
import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.entity.ContestProfile;
import com.amilingo.platform.module.contest.entity.ContestRegistration;
import com.amilingo.platform.module.contest.enums.ContestRole;
import com.amilingo.platform.module.contest.enums.RegistrationStatus;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
import com.amilingo.platform.module.contest.repository.ContestProfileRepository;
import com.amilingo.platform.module.contest.repository.ContestRegistrationRepository;
import com.amilingo.platform.module.user.entity.user.User;
import com.amilingo.platform.module.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 竞赛区：身份、比赛发布与学生报名。 */
@Service
public class CompetitionService {

    private static final String SYSTEM_ORGANIZER_NAME = "AmiLingo Academic Center";

    private final ContestProfileRepository profileRepository;
    private final CompetitionRepository competitionRepository;
    private final ContestRegistrationRepository registrationRepository;
    private final UserRepository userRepository;
    private final ContestAiService aiService;
    private final boolean roleSwitchEnabled;

    public CompetitionService(ContestProfileRepository profileRepository,
                              CompetitionRepository competitionRepository,
                              ContestRegistrationRepository registrationRepository,
                              UserRepository userRepository,
                              ContestAiService aiService,
                              @Value("${contest.role-switch.enabled:false}") boolean roleSwitchEnabled) {
        this.profileRepository = profileRepository;
        this.competitionRepository = competitionRepository;
        this.registrationRepository = registrationRepository;
        this.userRepository = userRepository;
        this.aiService = aiService;
        this.roleSwitchEnabled = roleSwitchEnabled;
    }

    /** 读取竞赛区身份，首次访问时创建默认的学生档案。 */
    @Transactional
    public ProfileView profile(Long userId) {
        return toProfileView(getOrCreateProfile(userId));
    }

    /** 切换竞赛区身份（学生 / 老师），只影响竞赛区。 */
    @Transactional
    public ProfileView updateProfile(Long userId, ContestRole role) {
        if (role == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Role is required");
        }
        if (!roleSwitchEnabled) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Role switching is disabled in this environment. Please contact an administrator.");
        }
        ContestProfile profile = getOrCreateProfile(userId);
        profile.setRole(role);
        return toProfileView(profileRepository.save(profile));
    }

    @Transactional(readOnly = true)
    public List<CompetitionView> listCompetitions(Long userId) {
        Set<Long> registeredContestIds = registrationRepository
                .findByUserIdAndStatus(userId, RegistrationStatus.REGISTERED)
                .stream()
                .map(ContestRegistration::getContestId)
                .collect(Collectors.toSet());
        return competitionRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(competition -> toCompetitionView(competition, userId,
                        registeredContestIds.contains(competition.getId())))
                .toList();
    }

    @Transactional
    public CompetitionView createCompetition(Long userId, CompetitionRequest request) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can publish competitions.");
        Competition competition = Competition.builder()
                .title(request.title().trim())
                .category(trimToNull(request.category()))
                .organizer(trimToNull(request.organizer()))
                .location(trimToNull(request.location()))
                .contestDate(request.contestDate())
                .registrationDeadline(request.registrationDeadline())
                .capacity(request.capacity())
                .contact(trimToNull(request.contact()))
                .description(trimToNull(request.description()))
                .article(trimToNull(request.article()))
                .createdBy(userId)
                .build();
        return toCompetitionView(competitionRepository.save(competition), userId, false);
    }

    /** Competition detail, including the AI-generated report. */
    @Transactional(readOnly = true)
    public CompetitionView competition(Long userId, Long contestId) {
        Competition competition = requireCompetition(contestId);
        boolean registeredByMe = registrationRepository
                .findByContestIdAndUserId(contestId, userId)
                .map(registration -> registration.getStatus() == RegistrationStatus.REGISTERED)
                .orElse(false);
        return toCompetitionView(competition, userId, registeredByMe);
    }

    /** Lists AI models the teacher can choose from. */
    @Transactional(readOnly = true)
    public AiModelView aiModels(Long userId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can use AI report generation.");
        return new AiModelView(aiService.availableModels(), aiService.defaultModel());
    }

    /** Asks the AI editor to draft a formal report for the teacher's draft. */
    @Transactional(readOnly = true)
    public AiReportView generateReport(Long userId, AiReportRequest request) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can generate competition reports.");
        return new AiReportView(aiService.generateReport(request));
    }

    @Transactional(readOnly = true)
    public List<CompetitionView> myCompetitions(Long userId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can view their published competitions.");
        return competitionRepository.findByCreatedByOrderByCreatedAtDesc(userId).stream()
                .map(competition -> toCompetitionView(competition, userId, false))
                .toList();
    }

    /** 发布者查看某场比赛的报名学生名单。 */
    @Transactional(readOnly = true)
    public List<ContestantView> contestants(Long userId, Long contestId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can view registrant lists.");
        Competition competition = requireCompetition(contestId);
        if (!competition.getCreatedBy().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only view registrants of your own competitions.");
        }
        return registrationRepository
                .findByContestIdAndStatusOrderByCreatedAtAsc(contestId, RegistrationStatus.REGISTERED)
                .stream()
                .map(this::toContestantView)
                .toList();
    }

    @Transactional
    public RegistrationView register(Long userId, Long contestId) {
        requireRole(userId, ContestRole.STUDENT, "Only students can register for competitions.");
        // 锁定比赛行后再校验名额，避免并发报名同时通过校验。
        Competition competition = competitionRepository.findByIdForUpdate(contestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Competition not found."));
        if (competition.getRegistrationDeadline() != null
                && competition.getRegistrationDeadline().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Registration has closed.");
        }

        ContestRegistration registration = registrationRepository
                .findByContestIdAndUserId(contestId, userId)
                .orElse(null);
        if (registration != null && registration.getStatus() == RegistrationStatus.REGISTERED) {
            return toRegistrationView(registration, competition);
        }

        long registeredCount = registrationRepository
                .countByContestIdAndStatus(contestId, RegistrationStatus.REGISTERED);
        if (competition.getCapacity() != null && registeredCount >= competition.getCapacity()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Registration is full.");
        }

        if (registration == null) {
            registration = ContestRegistration.builder()
                    .contestId(contestId)
                    .userId(userId)
                    .build();
        }
        registration.setStatus(RegistrationStatus.REGISTERED);
        return toRegistrationView(registrationRepository.save(registration), competition);
    }

    @Transactional
    public RegistrationView cancelRegistration(Long userId, Long contestId) {
        requireRole(userId, ContestRole.STUDENT, "Only students can cancel registrations.");
        Competition competition = requireCompetition(contestId);
        if (competition.getRegistrationDeadline() != null
                && competition.getRegistrationDeadline().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Registration has closed; cancellation is no longer available.");
        }
        ContestRegistration registration = registrationRepository
                .findByContestIdAndUserId(contestId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "You have not registered for this competition."));
        registration.setStatus(RegistrationStatus.CANCELLED);
        return toRegistrationView(registrationRepository.save(registration), competition);
    }

    @Transactional(readOnly = true)
    public List<RegistrationView> myRegistrations(Long userId) {
        return registrationRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(registration -> competitionRepository.findById(registration.getContestId())
                        .map(competition -> toRegistrationView(registration, competition))
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();
    }

    private ContestProfile getOrCreateProfile(Long userId) {
        return profileRepository.findByUserId(userId)
                .orElseGet(() -> profileRepository.save(ContestProfile.builder()
                        .userId(userId)
                        .role(ContestRole.STUDENT)
                        .build()));
    }

    private ContestRole roleOf(Long userId) {
        return profileRepository.findByUserId(userId)
                .map(ContestProfile::getRole)
                .orElse(ContestRole.STUDENT);
    }

    private void requireRole(Long userId, ContestRole expected, String message) {
        if (roleOf(userId) != expected) {
            throw new ApiException(HttpStatus.FORBIDDEN, message);
        }
    }

    private Competition requireCompetition(Long contestId) {
        return competitionRepository.findById(contestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Competition not found."));
    }

    private ProfileView toProfileView(ContestProfile profile) {
        return new ProfileView(
                String.valueOf(profile.getUserId()),
                profile.getRole().name(),
                displayName(profile.getUserId()),
                roleSwitchEnabled
        );
    }

    private CompetitionView toCompetitionView(Competition competition, Long userId, boolean registeredByMe) {
        long registeredCount = registrationRepository
                .countByContestIdAndStatus(competition.getId(), RegistrationStatus.REGISTERED);
        boolean full = competition.getCapacity() != null && registeredCount >= competition.getCapacity();
        boolean deadlinePassed = competition.getRegistrationDeadline() != null
                && competition.getRegistrationDeadline().isBefore(LocalDate.now());
        return new CompetitionView(
                String.valueOf(competition.getId()),
                competition.getTitle(),
                competition.getCategory(),
                competition.getOrganizer(),
                competition.getLocation(),
                competition.getContestDate(),
                competition.getRegistrationDeadline(),
                competition.getCapacity(),
                registeredCount,
                competition.getContact(),
                competition.getDescription(),
                competition.getArticle(),
                String.valueOf(competition.getCreatedBy()),
                displayName(competition.getCreatedBy()),
                competition.getCreatedBy().equals(userId),
                registeredByMe,
                full,
                deadlinePassed,
                competition.getCreatedAt()
        );
    }

    private RegistrationView toRegistrationView(ContestRegistration registration, Competition competition) {
        return new RegistrationView(
                String.valueOf(registration.getId()),
                String.valueOf(registration.getContestId()),
                competition == null ? "Competition removed" : competition.getTitle(),
                competition == null ? null : competition.getCategory(),
                competition == null ? null : competition.getOrganizer(),
                competition == null ? null : competition.getContestDate(),
                competition == null ? null : competition.getRegistrationDeadline(),
                registration.getStatus().name(),
                registration.getCreatedAt()
        );
    }

    private ContestantView toContestantView(ContestRegistration registration) {
        User user = userRepository.findUserById(registration.getUserId()).orElse(null);
        String username = user == null ? null : user.getUsername();
        return new ContestantView(
                String.valueOf(registration.getUserId()),
                displayName(registration.getUserId()),
                username,
                registration.getStatus().name(),
                registration.getCreatedAt()
        );
    }

    private String displayName(Long userId) {
        if (userId == null) {
            return "Unknown user";
        }
        if (userId == 0L) {
            return SYSTEM_ORGANIZER_NAME;
        }
        return userRepository.findUserById(userId)
                .map(user -> firstNonBlank(user.getNickname(), user.getUsername(), user.getEmail()))
                .orElse("User #" + userId);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}