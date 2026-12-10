package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiModelView;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiReportRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiReportView;
import com.amilingo.platform.module.contest.dto.ContestDtos.ArticleVersionView;
import com.amilingo.platform.module.contest.dto.ContestDtos.AuditLogView;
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
import com.amilingo.platform.module.contest.enums.RegistrationMode;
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
import java.util.HashMap;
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
    /** 被视为“仍然有效”的报名状态，取消、通知和名单导出都会用到。 */
    private static final List<RegistrationStatus> ACTIVE_REGISTRATIONS =
            List.of(RegistrationStatus.PENDING, RegistrationStatus.REGISTERED, RegistrationStatus.WAITLIST);
    /** 列表页需要统计的状态。 */
    private static final List<RegistrationStatus> COUNTED_REGISTRATIONS =
            List.of(RegistrationStatus.REGISTERED, RegistrationStatus.WAITLIST);
    private static final List<CompetitionStatus> HIDDEN_STATUSES =
            List.of(CompetitionStatus.DRAFT, CompetitionStatus.CANCELLED);

    private final ContestProfileRepository profileRepository;
    private final CompetitionRepository competitionRepository;
    private final ContestRegistrationRepository registrationRepository;
    private final ContestArticleVersionRepository versionRepository;
    private final UserRepository userRepository;
    private final ContestAiService aiService;
    private final ContestNotificationService notificationService;
    private final ContestRateLimiter rateLimiter;
    private final ContestAuditService auditService;
    private final Set<String> teacherUsernames;
    private final boolean roleSwitchEnabled;

    public CompetitionService(ContestProfileRepository profileRepository,
                              CompetitionRepository competitionRepository,
                              ContestRegistrationRepository registrationRepository,
                              ContestArticleVersionRepository versionRepository,
                              UserRepository userRepository,
                              ContestAiService aiService,
                              ContestNotificationService notificationService,
                              ContestRateLimiter rateLimiter,
                              ContestAuditService auditService,
                              @Value("${contest.teacher-usernames:}") String teacherUsernamesCsv,
                              @Value("${contest.role-switch.enabled:false}") boolean roleSwitchEnabled) {
        this.profileRepository = profileRepository;
        this.competitionRepository = competitionRepository;
        this.registrationRepository = registrationRepository;
        this.versionRepository = versionRepository;
        this.userRepository = userRepository;
        this.aiService = aiService;
        this.notificationService = notificationService;
        this.rateLimiter = rateLimiter;
        this.auditService = auditService;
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
        Map<Long, ContestRegistration> myRegistrations = myRegistrationMap(userId);
        List<Competition> visible = competitionRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(this::isPubliclyVisible)
                .toList();
        Map<Long, long[]> counts = countsFor(visible);
        return visible.stream()
                .map(competition -> toCompetitionView(
                        competition, userId, myRegistrations.get(competition.getId()), counts))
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
        String keywordFilter = keywordFilter(keyword);
        String categoryFilter = categoryFilter(category);
        String statusFilter = statusFilter(status);
        String sortValue = sortFilter(sort);
        LocalDate today = LocalDate.now();

        List<Competition> pageItems = competitionRepository.searchVisible(
                keywordFilter, categoryFilter, statusFilter, sortValue, today,
                safeSize, (long) safePage * safeSize);
        long total = competitionRepository.countVisible(
                keywordFilter, categoryFilter, statusFilter, today);
        List<String> categories = competitionRepository.findVisibleCategories(HIDDEN_STATUSES);

        Map<Long, ContestRegistration> myRegistrations = myRegistrationMap(userId);
        Map<Long, long[]> counts = countsFor(pageItems);
        List<CompetitionView> items = pageItems.stream()
                .map(competition -> toCompetitionView(
                        competition, userId, myRegistrations.get(competition.getId()), counts))
                .toList();
        return new CompetitionPage(items, total, safePage, safeSize, categories);
    }

    private boolean isPubliclyVisible(Competition competition) {
        return !HIDDEN_STATUSES.contains(competition.getStatus());
    }

    private String keywordFilter(String keyword) {
        String text = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        return text.isEmpty() ? null : "%" + text + "%";
    }

    private String categoryFilter(String category) {
        if (category == null || category.isBlank() || "ALL".equalsIgnoreCase(category.trim())) {
            return null;
        }
        return category.trim();
    }

    private String statusFilter(String status) {
        String value = status == null ? "ALL" : status.trim().toUpperCase(Locale.ROOT);
        return "OPEN".equals(value) || "CLOSED".equals(value) ? value : "ALL";
    }

    private String sortFilter(String sort) {
        String value = sort == null ? "newest" : sort.trim().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "deadline", "popular" -> value;
            default -> "newest";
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
        auditService.record(userId, saved.getId(),
                draft ? "COMPETITION_DRAFTED" : "COMPETITION_CREATED", saved.getTitle());
        return viewOf(saved, userId, null);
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
        auditService.record(userId, contestId, "COMPETITION_PUBLISHED", saved.getTitle());
        return viewOf(saved, userId,
                registrationRepository.findByContestIdAndUserId(contestId, userId).orElse(null));
    }

    /** Competition detail, including the AI-generated report. */
    @Transactional(readOnly = true)
    public CompetitionView competition(Long userId, Long contestId) {
        Competition competition = requireCompetition(contestId);
        // 草稿只允许发布者本人预览，其他用户按不存在处理。
        if (competition.getStatus() == CompetitionStatus.DRAFT
                && !competition.getCreatedBy().equals(userId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Competition not found.");
        }
        ContestRegistration registration = registrationRepository
                .findByContestIdAndUserId(contestId, userId)
                .orElse(null);
        return viewOf(competition, userId, registration);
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
        auditService.record(userId, contestId, "COMPETITION_UPDATED", saved.getTitle());
        return viewOf(saved, userId,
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
        auditService.record(userId, contestId,
                open ? "REGISTRATION_OPENED" : "REGISTRATION_CLOSED", saved.getTitle());
        if (!open) {
            notifyActiveRegistrants(saved, "REGISTRATION_CLOSED",
                    "Registration for \"" + saved.getTitle() + "\" is now closed.");
        }
        return viewOf(saved, userId,
                registrationRepository.findByContestIdAndUserId(contestId, userId).orElse(null));
    }

    /** Soft-deletes a competition and releases all active registrations. */
    @Transactional
    public CompetitionView cancelCompetition(Long userId, Long contestId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can remove competitions.");
        Competition competition = requireOwnedCompetition(userId, contestId);
        competition.setStatus(CompetitionStatus.CANCELLED);
        competitionRepository.save(competition);
        auditService.record(userId, contestId, "COMPETITION_REMOVED", competition.getTitle());
        List<ContestRegistration> active = registrationRepository
                .findByContestIdAndStatusInOrderByCreatedAtAsc(contestId, ACTIVE_REGISTRATIONS);
        active.forEach(registration -> notificationService.notify(
                registration.getUserId(), contestId, "COMPETITION_CANCELLED",
                "\"" + competition.getTitle() + "\" has been removed by the organizer."));
        active.forEach(registration -> registration.setStatus(RegistrationStatus.CANCELLED));
        registrationRepository.saveAll(active);
        return viewOf(competition, userId,
                registrationRepository.findByContestIdAndUserId(contestId, userId).orElse(null));
    }

    /** Lists AI models the teacher can choose from. */
    @Transactional(readOnly = true)
    public AiModelView aiModels(Long userId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can use AI report generation.");
        return new AiModelView(aiService.availableModels(), aiService.defaultModel());
    }

    /** Asks the AI editor to draft a formal report for the teacher's draft. */
    @Transactional
    public AiReportView generateReport(Long userId, AiReportRequest request) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can generate competition reports.");
        return aiService.generateReport(userId, request);
    }

    @Transactional(readOnly = true)
    public List<CompetitionView> myCompetitions(Long userId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can view their published competitions.");
        Map<Long, ContestRegistration> myRegistrations = myRegistrationMap(userId);
        List<Competition> competitions = competitionRepository.findByCreatedByOrderByCreatedAtDesc(userId);
        Map<Long, long[]> counts = countsFor(competitions);
        return competitions.stream()
                .map(competition -> toCompetitionView(
                        competition, userId, myRegistrations.get(competition.getId()), counts))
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
        List<ContestantView> contestants = contestants(userId, contestId);
        StringBuilder csv = new StringBuilder("Name,Username,Status,Registered at\r\n");
        for (ContestantView contestant : contestants) {
            csv.append(csvCell(contestant.displayName())).append(',')
                    .append(csvCell(contestant.username())).append(',')
                    .append(csvCell(contestant.status())).append(',')
                    .append(csvCell(String.valueOf(contestant.registeredAt()))).append("\r\n");
        }
        auditService.record(userId, contestId, "REGISTRANTS_EXPORTED", contestants.size() + " registrant(s)");
        return csv.toString();
    }

    @Transactional
    public RegistrationView register(Long userId, Long contestId) {
        return doRegister(userId, contestId, false);
    }

    /** 团队赛成员加入时由团队服务调用，跳过“仅个人赛”校验。 */
    @Transactional
    public RegistrationView registerTeamMember(Long userId, Long contestId) {
        return doRegister(userId, contestId, true);
    }

    private RegistrationView doRegister(Long userId, Long contestId, boolean teamMember) {
        requireRole(userId, ContestRole.STUDENT, "Only students can register for competitions.");
        rateLimiter.check(userId, "register");
        // 锁定比赛行后再校验名额，避免并发报名同时通过校验。
        Competition competition = competitionRepository.findByIdForUpdate(contestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Competition not found."));
        if (competition.isTeamMode() && !teamMember) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "This competition uses team registration. Create or join a team first.");
        }
        if (competition.getStatus() != CompetitionStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Registration is closed.");
        }
        if (competition.getRegistrationDeadline() != null
                && competition.getRegistrationDeadline().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Registration has closed.");
        }
        if (competition.getContestDate() != null
                && competition.getContestDate().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This competition has already ended.");
        }

        ContestRegistration registration = registrationRepository
                .findByContestIdAndUserId(contestId, userId)
                .orElse(null);
        if (registration != null && ACTIVE_REGISTRATIONS.contains(registration.getStatus())) {
            return toRegistrationView(registration, competition);
        }

        RegistrationStatus target;
        if (competition.isRequiresApproval()) {
            target = RegistrationStatus.PENDING;
        } else {
            long registeredCount = registrationRepository
                    .countByContestIdAndStatus(contestId, RegistrationStatus.REGISTERED);
            target = competition.getCapacity() != null
                    && registeredCount >= competition.getCapacity()
                    ? RegistrationStatus.WAITLIST
                    : RegistrationStatus.REGISTERED;
        }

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
        rateLimiter.check(userId, "cancel");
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
                .filter(item -> ACTIVE_REGISTRATIONS.contains(item.getStatus()))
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

    /** 老师审核通过一条待审核报名；名额已满时自动进入候补。 */
    @Transactional
    public ContestantView approveRegistration(Long userId, Long contestId, Long studentId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can approve registrations.");
        Competition competition = requireOwnedCompetition(userId, contestId);
        ContestRegistration registration = pendingRegistration(contestId, studentId);
        long registeredCount = registrationRepository
                .countByContestIdAndStatus(contestId, RegistrationStatus.REGISTERED);
        boolean full = competition.getCapacity() != null
                && registeredCount >= competition.getCapacity();
        registration.setStatus(full ? RegistrationStatus.WAITLIST : RegistrationStatus.REGISTERED);
        ContestRegistration saved = registrationRepository.save(registration);
        if (full) {
            notificationService.notify(studentId, contestId, "REGISTRATION_WAITLISTED",
                    "Your registration for \"" + competition.getTitle()
                            + "\" was approved, but the competition is full. You are on the waitlist.");
        } else {
            notificationService.notify(studentId, contestId, "REGISTRATION_APPROVED",
                    "Your registration for \"" + competition.getTitle() + "\" was approved.");
        }
        auditService.record(userId, contestId, "REGISTRATION_APPROVED",
                "student " + studentId + " -> " + saved.getStatus().name());
        return toContestantView(saved);
    }

    /** 老师拒绝一条待审核报名。 */
    @Transactional
    public ContestantView rejectRegistration(Long userId, Long contestId, Long studentId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can reject registrations.");
        Competition competition = requireOwnedCompetition(userId, contestId);
        ContestRegistration registration = pendingRegistration(contestId, studentId);
        registration.setStatus(RegistrationStatus.CANCELLED);
        ContestRegistration saved = registrationRepository.save(registration);
        notificationService.notify(studentId, contestId, "REGISTRATION_REJECTED",
                "Your registration request for \"" + competition.getTitle() + "\" was declined.");
        auditService.record(userId, contestId, "REGISTRATION_REJECTED", "student " + studentId);
        return toContestantView(saved);
    }

    private ContestRegistration pendingRegistration(Long contestId, Long studentId) {
        return registrationRepository.findByContestIdAndUserId(contestId, studentId)
                .filter(item -> item.getStatus() == RegistrationStatus.PENDING)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "No pending registration found for this student."));
    }

    @Transactional(readOnly = true)
    public List<RegistrationView> myRegistrations(Long userId) {
        List<ContestRegistration> registrations =
                registrationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        if (registrations.isEmpty()) {
            return List.of();
        }
        List<Long> contestIds = registrations.stream()
                .map(ContestRegistration::getContestId)
                .distinct()
                .toList();
        Map<Long, Competition> competitions = competitionRepository.findAllById(contestIds).stream()
                .collect(Collectors.toMap(Competition::getId, competition -> competition));
        return registrations.stream()
                .map(registration -> toRegistrationView(
                        registration, competitions.get(registration.getContestId())))
                .toList();
    }

    /** 详情页相关推荐：同分类的最近 3 场比赛。 */
    @Transactional(readOnly = true)
    public List<CompetitionView> relatedCompetitions(Long userId, Long contestId) {
        Competition competition = requireCompetition(contestId);
        if (competition.getCategory() == null || competition.getCategory().isBlank()) {
            return List.of();
        }
        List<Competition> related = competitionRepository
                .findTop3ByCategoryIgnoreCaseAndIdNotAndStatusInOrderByCreatedAtDesc(
                        competition.getCategory(), contestId,
                        List.of(CompetitionStatus.PUBLISHED, CompetitionStatus.CLOSED));
        Map<Long, ContestRegistration> myRegistrations = myRegistrationMap(userId);
        Map<Long, long[]> counts = countsFor(related);
        return related.stream()
                .map(item -> toCompetitionView(
                        item, userId, myRegistrations.get(item.getId()), counts))
                .toList();
    }

    /** 发布者查看比赛的操作审计记录。 */
    @Transactional(readOnly = true)
    public List<AuditLogView> auditLog(Long userId, Long contestId) {
        requireRole(userId, ContestRole.TEACHER, "Only teachers can view audit logs.");
        Competition competition = requireCompetition(contestId);
        if (!competition.getCreatedBy().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only view audit logs of your own competitions.");
        }
        return auditService.list(contestId).stream()
                .map(log -> new AuditLogView(
                        String.valueOf(log.getId()),
                        log.getAction(),
                        log.getDetail(),
                        displayName(log.getActorId()),
                        log.getCreatedAt()))
                .toList();
    }

    /** 一次释放多个名额时循环补满候补队列。 */
    private void promoteWaitlist(Competition competition) {
        Integer capacity = competition.getCapacity();
        if (capacity == null) {
            return;
        }
        long registeredCount = registrationRepository
                .countByContestIdAndStatus(competition.getId(), RegistrationStatus.REGISTERED);
        int slots = (int) Math.max(0, capacity - registeredCount);
        if (slots <= 0) {
            return;
        }
        List<ContestRegistration> promoted = registrationRepository
                .findByContestIdAndStatusOrderByCreatedAtAsc(
                        competition.getId(), RegistrationStatus.WAITLIST)
                .stream()
                .limit(slots)
                .toList();
        if (promoted.isEmpty()) {
            return;
        }
        promoted.forEach(registration -> registration.setStatus(RegistrationStatus.REGISTERED));
        registrationRepository.saveAll(promoted);
        promoted.forEach(registration -> notificationService.notify(
                registration.getUserId(), competition.getId(), "PROMOTED",
                "A spot opened up. You are now registered for \"" + competition.getTitle() + "\"."));
    }

    private void notifyRegistration(ContestRegistration registration, Competition competition) {
        String title = competition.getTitle();
        String status = registration.getStatus().name();
        String message = switch (registration.getStatus()) {
            case PENDING -> "\"" + title + "\" requires organizer approval. Your request was submitted.";
            case WAITLIST -> "\"" + title + "\" is full. You joined the waitlist.";
            default -> "You are registered for \"" + title + "\".";
        };
        notificationService.notify(registration.getUserId(), competition.getId(), status, message);
        if (competition.getCreatedBy() != null
                && !competition.getCreatedBy().equals(registration.getUserId())) {
            String teacherMessage = registration.getStatus() == RegistrationStatus.PENDING
                    ? "New registration request awaiting approval for \"" + title + "\"."
                    : registration.getStatus() == RegistrationStatus.WAITLIST
                            ? "New waitlist signup for \"" + title + "\"."
                            : "New registration for \"" + title + "\".";
            notificationService.notify(competition.getCreatedBy(), competition.getId(),
                    "NEW_REGISTRATION", teacherMessage);
        }
    }

    private void notifyActiveRegistrants(Competition competition, String type, String message) {
        registrationRepository
                .findByContestIdAndStatusInOrderByCreatedAtAsc(
                        competition.getId(), ACTIVE_REGISTRATIONS)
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
        if (request.requiresApproval() != null) {
            competition.setRequiresApproval(request.requiresApproval());
        }
        if (request.registrationMode() != null) {
            competition.setRegistrationMode(request.registrationMode());
        }
        competition.setMaxTeamSize(request.registrationMode() == RegistrationMode.TEAM
                ? request.maxTeamSize() : null);
        competition.setSubmissionDeadline(request.submissionDeadline());
        if (request.blindReview() != null) {
            competition.setBlindReview(request.blindReview());
        }
        competition.setJudgeDeadline(request.judgeDeadline());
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
    public ContestRole roleOf(Long userId) {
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

    private Map<Long, ContestRegistration> myRegistrationMap(Long userId) {
        return registrationRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .collect(Collectors.toMap(ContestRegistration::getContestId, registration -> registration,
                        (first, second) -> first));
    }

    /** 批量取报名/候补计数，返回 contestId -> [registered, waitlist]。 */
    private Map<Long, long[]> countsFor(List<Competition> competitions) {
        if (competitions.isEmpty()) {
            return Map.of();
        }
        List<Long> contestIds = competitions.stream()
                .map(Competition::getId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, long[]> counts = new HashMap<>();
        for (Object[] row : registrationRepository.countGroupedByContestIds(
                contestIds, COUNTED_REGISTRATIONS)) {
            if (row == null || row.length < 3 || !(row[0] instanceof Number id)
                    || !(row[2] instanceof Number amount)) {
                continue;
            }
            RegistrationStatus status = row[1] instanceof RegistrationStatus value
                    ? value : RegistrationStatus.valueOf(String.valueOf(row[1]));
            long[] pair = counts.computeIfAbsent(id.longValue(), ignored -> new long[2]);
            if (status == RegistrationStatus.REGISTERED) {
                pair[0] += amount.longValue();
            } else if (status == RegistrationStatus.WAITLIST) {
                pair[1] += amount.longValue();
            }
        }
        return counts;
    }

    private CompetitionView viewOf(Competition competition, Long userId, ContestRegistration registration) {
        return toCompetitionView(competition, userId, registration, countsFor(List.of(competition)));
    }

    private CompetitionView toCompetitionView(Competition competition, Long userId,
                                              ContestRegistration registration, Map<Long, long[]> counts) {
        long[] pair = counts.getOrDefault(competition.getId(), new long[2]);
        return toCompetitionView(competition, userId, registration, pair[0], pair[1]);
    }

    private CompetitionView toCompetitionView(Competition competition, Long userId,
                                              ContestRegistration registration,
                                              long registeredCount, long waitlistCount) {
        boolean full = competition.getCapacity() != null && registeredCount >= competition.getCapacity();
        boolean deadlinePassed = competition.getStatus() != CompetitionStatus.PUBLISHED
                || (competition.getRegistrationDeadline() != null
                && competition.getRegistrationDeadline().isBefore(LocalDate.now()));
        boolean ended = competition.getContestDate() != null
                && competition.getContestDate().isBefore(LocalDate.now());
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
                competition.isRequiresApproval(),
                competition.getRegistrationMode() == null
                        ? RegistrationMode.INDIVIDUAL.name()
                        : competition.getRegistrationMode().name(),
                competition.getMaxTeamSize(),
                competition.getSubmissionDeadline(),
                competition.isResultsPublished(),
                competition.isBlindReview(),
                competition.getJudgeDeadline(),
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
                ended,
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

    /**
     * CSV 单元格转义：除引号外，还要防止以 = + - @ 开头的文本在 Excel 中被当作公式执行。
     */
    String csvCell(String value) {
        if (value == null) {
            return "\"\"";
        }
        String safe = value;
        if (!safe.isEmpty()) {
            char first = safe.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@'
                    || first == '\t' || first == '\r') {
                safe = "'" + safe;
            }
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}