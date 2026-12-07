package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiModelView;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiReportRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiReportView;
import com.amilingo.platform.module.contest.dto.ContestDtos.ArticleVersionView;
import com.amilingo.platform.module.contest.dto.ContestDtos.CompetitionPage;
import com.amilingo.platform.module.contest.dto.ContestDtos.CompetitionRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.CompetitionView;
import com.amilingo.platform.module.contest.dto.ContestDtos.ContestantView;
import com.amilingo.platform.module.contest.dto.ContestDtos.ProfileView;
import com.amilingo.platform.module.contest.dto.ContestDtos.RegistrationView;
import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.entity.ContestArticleVersion;
import com.amilingo.platform.module.contest.entity.ContestProfile;
import com.amilingo.platform.module.contest.entity.ContestRegistration;
import com.amilingo.platform.module.contest.enums.CompetitionStatus;
import com.amilingo.platform.module.contest.enums.ContestRole;
import com.amilingo.platform.module.contest.enums.RegistrationStatus;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
import com.amilingo.platform.module.contest.repository.ContestArticleVersionRepository;
import com.amilingo.platform.module.contest.repository.ContestProfileRepository;
import com.amilingo.platform.module.contest.repository.ContestRegistrationRepository;
import com.amilingo.platform.module.user.entity.user.User;
import com.amilingo.platform.module.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 竞赛区：身份、比赛发布与学生报名。 */
@Service
public class CompetitionService {

    private static final String SYSTEM_ORGANIZER_NAME = "AmiLingo Academic Center";
    private static final List<RegistrationStatus> ACTIVE_REGISTRATIONS =
            List.of(RegistrationStatus.REGISTERED, RegistrationStatus.WAITLIST);

    private final ContestProfileRepository profileRepository;
    private final CompetitionRepository competitionRepository;
    private final ContestRegistrationRepository registrationRepository;
    private final ContestArticleVersionRepository versionRepository;
    private final UserRepository userRepository;
    private final ContestAiService aiService;
    private final ContestNotificationService notificationService;
    private final Set<String> teacherUsernames;
    private final boolean roleSwitchEnabled;

    public CompetitionService(ContestProfileRepository profileRepository,
                              CompetitionRepository competitionRepository,
                              ContestRegistrationRepository registrationRepository,
                              ContestArticleVersionRepository versionRepository,
                              UserRepository userRepository,
                              ContestAiService aiService,
                              ContestNotificationService notificationService,
                              @Value("${contest.teacher-usernames:}") String teacherUsernamesCsv,
                              @Value("${contest.role-switch.enabled:false}") boolean roleSwitchEnabled) {
        this.profileRepository = profileRepository;
        this.competitionRepository = competitionRepository;
        this.registrationRepository = registrationRepository;
        this.versionRepository = versionRepository;
        this.userRepository = userRepository;
        this.aiService = aiService;
        this.notificationService = notificationService;
        this.teacherUsernames = Arrays.stream((teacherUsernamesCsv == null ? "" : teacherUsernamesCsv).split(","))
                .map(String::trim)
                .map(String::toLowerCase)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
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
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Role switching is disabled in this environment. Please contact an administrator.");
        }
        ContestProfile profile = getOrCreateProfile(userId);
        profile.setRole(role);
        return toProfileView(profileRepository.save(profile));
    }

    @Transactional(readOnly = true)
    public List<CompetitionView> listCompetitions(Long userId) {
        Map<Long, ContestRegistration> myRegistrations = registrationRepository
                .findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .collect(Collectors.toMap(ContestRegistration::getContestId, registration -> registration,
                        (first, second) -> first));
        return competitionRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(this::isPubliclyVisible)
                .map(competition -> toCompetitionView(competition, userId, myRegistrations.get(competition.getId())))
                .toList();
    }

    /**
     * Server-side filtered and paginated competition board.
     *
     * @param keyword  free-text match over title, organizer, location and category
     * @param category exact category filter, or blank / "ALL" for every category
     * @param status   OPEN / CLOSED / ALL status filter
     * @param sort     newest / deadline / popular
     */
    @Transactional(readOnly = true)
    public CompetitionPage searchCompetitions(Long userId, String keyword, String category,
                                              String status, String sort, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 50);
        int safePage = Math.max(page, 0);
        String text = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        String categoryFilter = category == null ? "" : category.trim();

        Map<Long, ContestRegistration> myRegistrations = registrationRepository
                .findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .collect(Collectors.toMap(ContestRegistration::getContestId, registration -> registration,
                        (first, second) -> first));

        List<Competition> base = competitionRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(this::isPubliclyVisible)
                .toList();
        List<String> categories = base.stream()
                .map(Competition::getCategory)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .distinct()
                .sorted()
                .toList();

        List<Competition> filtered = base.stream()
                .filter(competition -> categoryFilter.isBlank() || "ALL".equalsIgnoreCase(categoryFilter)
                        || categoryFilter.equalsIgnoreCase(competition.getCategory()))
                .filter(competition -> matchesKeyword(competition, text))
                .filter(competition -> matchesStatus(competition, status))
                .toList();

        Comparator<Competition> comparator = comparatorFor(sort);
        List<Competition> sorted = filtered.stream().sorted(comparator).toList();

        int from = Math.min(safePage * safeSize, sorted.size());
        int to = Math.min(from + safeSize, sorted.size());
        List<CompetitionView> items = sorted.subList(from, to).stream()
                .map(competition -> toCompetitionView(
                        competition, userId, myRegistrations.get(competition.getId())))
                .toList();
        return new CompetitionPage(items, sorted.size(), safePage, safeSize, categories);
    }

    private boolean isPubliclyVisible(Competition competition) {
        return competition.getStatus() != CompetitionStatus.DRAFT
                && competition.getStatus() != CompetitionStatus.CANCELLED;
    }

    private boolean matchesKeyword(Competition competition, String keyword) {
        if (keyword.isEmpty()) {
            return true;
        }
        return Arrays.asList(
                        competition.getTitle(),
                        competition.getOrganizer(),
                        competition.getLocation(),
                        competition.getCategory())
                .stream()
                .filter(Objects::nonNull)
                .anyMatch(value -> value.toLowerCase(Locale.ROOT).contains(keyword));
    }

    private boolean matchesStatus(Competition competition, String status) {
        String value = status == null ? "ALL" : status.trim().toUpperCase(Locale.ROOT);
        if (value.isEmpty() || "ALL".equals(value)) {
            return true;
        }
        boolean open = competition.getStatus() == CompetitionStatus.PUBLISHED
                && (competition.getRegistrationDeadline() == null
                || !competition.getRegistrationDeadline().isBefore(LocalDate.now()));
        if ("OPEN".equals(value)) {
            return open;
        }
        if ("CLOSED".equals(value)) {
            return !open;
        }
        return true;
    }

    private Comparator<Competition> comparatorFor(String sort) {
        String value = sort == null ? "newest" : sort.trim().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "deadline" -> Comparator
                    .comparing(Competition::getRegistrationDeadline,
                            Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(Competition::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));
            case "popular" -> Comparator
                    .comparingLong((Competition competition) -> registrationRepository
                            .countByContestIdAndStatus(competition.getId(), RegistrationStatus.REGISTERED))
                    .reversed();
            default -> Comparator.comparing(Competition::getCreatedAt,
                    Comparator.nullsLast(Comparator.reverseOrder()));
        };
    }

    @Transactional
    public CompetitionView createCompetition(Long userId, CompetitionRequest request) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can publish competitions.");
        boolean draft = Boolean.TRUE.equals(request.draft());
        Competition competition = Competition.builder()
                .status(draft ? CompetitionStatus.DRAFT : CompetitionStatus.PUBLISHED)
                .createdBy(userId)
                .build();
        applyRequest(competition, request);
        Competition saved = competitionRepository.save(competition);
        saveVersion(saved, userId);
        return toCompetitionView(saved, userId, null);
    }

    /** Publishes a draft competition so students can see and register. */
    @Transactional
    public CompetitionView publishCompetition(Long userId, Long contestId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can publish competitions.");
        Competition competition = requireOwnedCompetition(userId, contestId);
        if (competition.getStatus() == CompetitionStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cancelled competitions cannot be published.");
        }
        competition.setStatus(CompetitionStatus.PUBLISHED);
        Competition saved = competitionRepository.save(competition);
        return toCompetitionView(saved, userId,
                registrationRepository.findByContestIdAndUserId(contestId, userId).orElse(null));
    }

    /** Competition detail, including the AI-generated report. */
    @Transactional(readOnly = true)
    public CompetitionView competition(Long userId, Long contestId) {
        Competition competition = requireCompetition(contestId);
        ContestRegistration registration = registrationRepository
                .findByContestIdAndUserId(contestId, userId)
                .orElse(null);
        return toCompetitionView(competition, userId, registration);
    }

    /** Updates an existing competition; only the teacher who published it may edit. */
    @Transactional
    public CompetitionView updateCompetition(Long userId, Long contestId, CompetitionRequest request) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can edit competitions.");
        Competition competition = requireOwnedCompetition(userId, contestId);
        if (competition.getStatus() == CompetitionStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cancelled competitions cannot be edited.");
        }
        String previousArticle = competition.getArticle();
        applyRequest(competition, request);
        Competition saved = competitionRepository.save(competition);
        if (!Objects.equals(trimToNull(previousArticle), trimToNull(saved.getArticle()))) {
            saveVersion(saved, userId);
        }
        return toCompetitionView(saved, userId,
                registrationRepository.findByContestIdAndUserId(contestId, userId).orElse(null));
    }

    /** Lists previous versions of a competition's report for the publisher. */
    @Transactional(readOnly = true)
    public List<ArticleVersionView> articleVersions(Long userId, Long contestId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can view report versions.");
        Competition competition = requireCompetition(contestId);
        if (!competition.getCreatedBy().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only view versions of your own competitions.");
        }
        return versionRepository.findByContestIdOrderByCreatedAtDesc(contestId).stream()
                .map(version -> new ArticleVersionView(
                        String.valueOf(version.getId()),
                        version.getArticle(),
                        displayName(version.getCreatedBy()),
                        version.getCreatedAt()))
                .toList();
    }

    /** Closes or reopens registration for a competition. */
    @Transactional
    public CompetitionView setRegistrationOpen(Long userId, Long contestId, boolean open) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can change registration status.");
        Competition competition = requireOwnedCompetition(userId, contestId);
        if (competition.getStatus() == CompetitionStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cancelled competitions cannot be reopened.");
        }
        if (competition.getStatus() == CompetitionStatus.DRAFT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Publish the draft before opening registration.");
        }
        competition.setStatus(open ? CompetitionStatus.PUBLISHED : CompetitionStatus.CLOSED);
        Competition saved = competitionRepository.save(competition);
        if (!open) {
            notifyActiveRegistrants(saved, "REGISTRATION_CLOSED",
                    "Registration for \"" + saved.getTitle() + "\" is now closed.");
        }
        return toCompetitionView(saved, userId,
                registrationRepository.findByContestIdAndUserId(contestId, userId).orElse(null));
    }

    /** Soft-deletes a competition and releases all active registrations. */
    @Transactional
    public CompetitionView cancelCompetition(Long userId, Long contestId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can remove competitions.");
        Competition competition = requireOwnedCompetition(userId, contestId);
        competition.setStatus(CompetitionStatus.CANCELLED);
        competitionRepository.save(competition);
        List<ContestRegistration> active = registrationRepository
                .findByContestIdAndStatusInOrderByCreatedAtAsc(contestId, ACTIVE_REGISTRATIONS);
        active.forEach(registration -> notificationService.notify(
                registration.getUserId(), contestId, "COMPETITION_CANCELLED",
                "\"" + competition.getTitle() + "\" has been removed by the organizer."));
        active.forEach(registration -> registration.setStatus(RegistrationStatus.CANCELLED));
        registrationRepository.saveAll(active);
        return toCompetitionView(competition, userId,
                registrationRepository.findByContestIdAndUserId(contestId, userId).orElse(null));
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
        return aiService.generateReport(userId, request);
    }

    @Transactional(readOnly = true)
    public List<CompetitionView> myCompetitions(Long userId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can view their published competitions.");
        Map<Long, ContestRegistration> myRegistrations = registrationRepository
                .findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .collect(Collectors.toMap(ContestRegistration::getContestId, registration -> registration,
                        (first, second) -> first));
        return competitionRepository.findByCreatedByOrderByCreatedAtDesc(userId).stream()
                .map(competition -> toCompetitionView(competition, userId, myRegistrations.get(competition.getId())))
                .toList();
    }

    /** 发布者查看某场比赛的报名与候补学生名单。 */
    @Transactional(readOnly = true)
    public List<ContestantView> contestants(Long userId, Long contestId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can view registrant lists.");
        Competition competition = requireCompetition(contestId);
        if (!competition.getCreatedBy().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only view registrants of your own competitions.");
        }
        return registrationRepository
                .findByContestIdAndStatusInOrderByCreatedAtAsc(contestId, ACTIVE_REGISTRATIONS)
                .stream()
                .map(this::toContestantView)
                .toList();
    }

    @Transactional(readOnly = true)
    public String contestantsCsv(Long userId, Long contestId) {
        StringBuilder csv = new StringBuilder("Name,Username,Status,Registered at\r\n");
        for (ContestantView contestant : contestants(userId, contestId)) {
            csv.append(csvCell(contestant.displayName())).append(',')
                    .append(csvCell(contestant.username())).append(',')
                    .append(csvCell(contestant.status())).append(',')
                    .append(csvCell(String.valueOf(contestant.registeredAt()))).append("\r\n");
        }
        return csv.toString();
    }

    @Transactional
    public RegistrationView register(Long userId, Long contestId) {
        requireRole(userId, ContestRole.STUDENT, "Only students can register for competitions.");
        // 锁定比赛行后再校验名额，避免并发报名同时通过校验。
        Competition competition = competitionRepository.findByIdForUpdate(contestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Competition not found."));
        if (competition.getStatus() != CompetitionStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Registration is closed.");
        }
        if (competition.getRegistrationDeadline() != null
                && competition.getRegistrationDeadline().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Registration has closed.");
        }

        ContestRegistration registration = registrationRepository
                .findByContestIdAndUserId(contestId, userId)
                .orElse(null);
        if (registration != null && (registration.getStatus() == RegistrationStatus.REGISTERED
                || registration.getStatus() == RegistrationStatus.WAITLIST)) {
            return toRegistrationView(registration, competition);
        }

        long registeredCount = registrationRepository
                .countByContestIdAndStatus(contestId, RegistrationStatus.REGISTERED);
        RegistrationStatus target = competition.getCapacity() != null
                && registeredCount >= competition.getCapacity()
                ? RegistrationStatus.WAITLIST
                : RegistrationStatus.REGISTERED;

        if (registration == null) {
            registration = ContestRegistration.builder()
                    .contestId(contestId)
                    .userId(userId)
                    .build();
        }
        registration.setStatus(target);
        ContestRegistration saved = registrationRepository.save(registration);
        notifyRegistration(saved, competition);
        return toRegistrationView(saved, competition);
    }

    @Transactional
    public RegistrationView cancelRegistration(Long userId, Long contestId) {
        requireRole(userId, ContestRole.STUDENT, "Only students can cancel registrations.");
        Competition competition = competitionRepository.findByIdForUpdate(contestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Competition not found."));
        LocalDate cutoff = competition.getCancellationDeadline() != null
                ? competition.getCancellationDeadline()
                : competition.getRegistrationDeadline();
        if (cutoff != null && cutoff.isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The cancellation deadline has passed.");
        }
        ContestRegistration registration = registrationRepository
                .findByContestIdAndUserId(contestId, userId)
                .filter(item -> item.getStatus() == RegistrationStatus.REGISTERED
                        || item.getStatus() == RegistrationStatus.WAITLIST)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "You are not registered for this competition."));

        boolean wasRegistered = registration.getStatus() == RegistrationStatus.REGISTERED;
        registration.setStatus(RegistrationStatus.CANCELLED);
        registrationRepository.save(registration);
        notificationService.notify(userId, contestId, "REGISTRATION_CANCELLED",
                "Your registration for \"" + competition.getTitle() + "\" was cancelled.");

        if (wasRegistered && competition.getStatus() != CompetitionStatus.CANCELLED
                && competition.getCapacity() != null) {
            promoteWaitlist(competition);
        }
        return toRegistrationView(registration, competition);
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

    private void promoteWaitlist(Competition competition) {
        long registeredCount = registrationRepository
                .countByContestIdAndStatus(competition.getId(), RegistrationStatus.REGISTERED);
        if (competition.getCapacity() != null && registeredCount >= competition.getCapacity()) {
            return;
        }
        registrationRepository
                .findFirstByContestIdAndStatusOrderByCreatedAtAsc(competition.getId(), RegistrationStatus.WAITLIST)
                .ifPresent(next -> {
                    next.setStatus(RegistrationStatus.REGISTERED);
                    registrationRepository.save(next);
                    notificationService.notify(next.getUserId(), competition.getId(), "PROMOTED",
                            "A spot opened up. You are now registered for \"" + competition.getTitle() + "\".");
                });
    }

    private void notifyRegistration(ContestRegistration registration, Competition competition) {
        String title = competition.getTitle();
        String type = registration.getStatus().name();
        String message = registration.getStatus() == RegistrationStatus.WAITLIST
                ? "\"" + title + "\" is full. You joined the waitlist."
                : "You are registered for \"" + title + "\".";
        notificationService.notify(registration.getUserId(), competition.getId(), type, message);
        if (competition.getCreatedBy() != null
                && !competition.getCreatedBy().equals(registration.getUserId())) {
            notificationService.notify(competition.getCreatedBy(), competition.getId(), "NEW_REGISTRATION",
                    registration.getStatus() == RegistrationStatus.WAITLIST
                            ? "New waitlist signup for \"" + title + "\"."
                            : "New registration for \"" + title + "\".");
        }
    }

    private void notifyActiveRegistrants(Competition competition, String type, String message) {
        registrationRepository
                .findByContestIdAndStatusInOrderByCreatedAtAsc(competition.getId(), ACTIVE_REGISTRATIONS)
                .forEach(registration -> {
                    if (!registration.getUserId().equals(competition.getCreatedBy())) {
                        notificationService.notify(registration.getUserId(), competition.getId(), type, message);
                    }
                });
    }

    /** Stores a snapshot of the report when it changes, keeping the most recent 10 versions. */
    private void saveVersion(Competition competition, Long userId) {
        String article = trimToNull(competition.getArticle());
        if (article == null) {
            return;
        }
        versionRepository.save(ContestArticleVersion.builder()
                .contestId(competition.getId())
                .article(article)
                .createdBy(userId)
                .build());
        List<ContestArticleVersion> versions = versionRepository
                .findByContestIdOrderByCreatedAtDesc(competition.getId());
        if (versions.size() > 10) {
            versionRepository.deleteAll(versions.subList(10, versions.size()));
        }
    }

    private void applyRequest(Competition competition, CompetitionRequest request) {
        competition.setTitle(request.title().trim());
        competition.setCategory(trimToNull(request.category()));
        competition.setOrganizer(trimToNull(request.organizer()));
        competition.setLocation(trimToNull(request.location()));
        competition.setContestDate(request.contestDate());
        competition.setRegistrationDeadline(request.registrationDeadline());
        competition.setCancellationDeadline(request.cancellationDeadline());
        competition.setCapacity(request.capacity());
        competition.setContact(trimToNull(request.contact()));
        competition.setDescription(trimToNull(request.description()));
        competition.setArticle(trimToNull(request.article()));
    }

    private Competition requireOwnedCompetition(Long userId, Long contestId) {
        Competition competition = requireCompetition(contestId);
        if (!competition.getCreatedBy().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only manage your own competitions.");
        }
        return competition;
    }

    private ContestProfile getOrCreateProfile(Long userId) {
        return profileRepository.findByUserId(userId)
                .orElseGet(() -> profileRepository.save(ContestProfile.builder()
                        .userId(userId)
                        .role(ContestRole.STUDENT)
                        .build()));
    }

    /**
     * Effective contest role. The server-side teacher allowlist always wins; the self-service
     * switch is only honored in environments where it is explicitly enabled.
     */
    private ContestRole roleOf(Long userId) {
        boolean allowlisted = userRepository.findUserById(userId)
                .map(User::getUsername)
                .filter(Objects::nonNull)
                .map(username -> teacherUsernames.contains(username.toLowerCase()))
                .orElse(false);
        if (allowlisted) {
            return ContestRole.TEACHER;
        }
        if (roleSwitchEnabled) {
            return profileRepository.findByUserId(userId)
                    .map(ContestProfile::getRole)
                    .orElse(ContestRole.STUDENT);
        }
        return ContestRole.STUDENT;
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
                roleOf(profile.getUserId()).name(),
                displayName(profile.getUserId()),
                roleSwitchEnabled
        );
    }

    private CompetitionView toCompetitionView(Competition competition, Long userId, ContestRegistration registration) {
        long registeredCount = registrationRepository
                .countByContestIdAndStatus(competition.getId(), RegistrationStatus.REGISTERED);
        long waitlistCount = registrationRepository
                .countByContestIdAndStatus(competition.getId(), RegistrationStatus.WAITLIST);
        boolean full = competition.getCapacity() != null && registeredCount >= competition.getCapacity();
        boolean deadlinePassed = competition.getStatus() != CompetitionStatus.PUBLISHED
                || (competition.getRegistrationDeadline() != null
                && competition.getRegistrationDeadline().isBefore(LocalDate.now()));
        String myStatus = registration == null ? null : registration.getStatus().name();
        return new CompetitionView(
                String.valueOf(competition.getId()),
                competition.getTitle(),
                competition.getCategory(),
                competition.getOrganizer(),
                competition.getLocation(),
                competition.getContestDate(),
                competition.getRegistrationDeadline(),
                competition.getCancellationDeadline(),
                competition.getCapacity(),
                registeredCount,
                waitlistCount,
                competition.getContact(),
                competition.getDescription(),
                competition.getArticle(),
                String.valueOf(competition.getCreatedBy()),
                displayName(competition.getCreatedBy()),
                competition.getCreatedBy().equals(userId),
                registration != null && registration.getStatus() == RegistrationStatus.REGISTERED,
                registration != null && registration.getStatus() == RegistrationStatus.WAITLIST,
                myStatus,
                full,
                deadlinePassed,
                competition.getStatus().name(),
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
                competition == null ? null : competition.getCancellationDeadline(),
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

    private String csvCell(String value) {
        if (value == null) {
            return "\"\"";
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}