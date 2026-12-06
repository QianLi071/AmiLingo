package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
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

    private static final String SYSTEM_ORGANIZER_NAME = "AmiLingo 学术中心";

    private final ContestProfileRepository profileRepository;
    private final CompetitionRepository competitionRepository;
    private final ContestRegistrationRepository registrationRepository;
    private final UserRepository userRepository;
    private final boolean roleSwitchEnabled;

    public CompetitionService(ContestProfileRepository profileRepository,
                              CompetitionRepository competitionRepository,
                              ContestRegistrationRepository registrationRepository,
                              UserRepository userRepository,
                              @Value("${contest.role-switch.enabled:false}") boolean roleSwitchEnabled) {
        this.profileRepository = profileRepository;
        this.competitionRepository = competitionRepository;
        this.registrationRepository = registrationRepository;
        this.userRepository = userRepository;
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
            throw new ApiException(HttpStatus.BAD_REQUEST, "身份不能为空");
        }
        if (!roleSwitchEnabled) {
            throw new ApiException(HttpStatus.FORBIDDEN, "当前环境不支持自行切换身份，请联系管理员分配");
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
        requireRole(userId, ContestRole.TEACHER, "只有老师身份可以发布比赛");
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
                .createdBy(userId)
                .build();
        return toCompetitionView(competitionRepository.save(competition), userId, false);
    }

    @Transactional(readOnly = true)
    public List<CompetitionView> myCompetitions(Long userId) {
        requireRole(userId, ContestRole.TEACHER, "只有老师身份可以查看发布的比赛");
        return competitionRepository.findByCreatedByOrderByCreatedAtDesc(userId).stream()
                .map(competition -> toCompetitionView(competition, userId, false))
                .toList();
    }

    /** 发布者查看某场比赛的报名学生名单。 */
    @Transactional(readOnly = true)
    public List<ContestantView> contestants(Long userId, Long contestId) {
        requireRole(userId, ContestRole.TEACHER, "只有老师身份可以查看报名名单");
        Competition competition = requireCompetition(contestId);
        if (!competition.getCreatedBy().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "只能查看自己发布的比赛报名名单");
        }
        return registrationRepository
                .findByContestIdAndStatusOrderByCreatedAtAsc(contestId, RegistrationStatus.REGISTERED)
                .stream()
                .map(this::toContestantView)
                .toList();
    }

    @Transactional
    public RegistrationView register(Long userId, Long contestId) {
        requireRole(userId, ContestRole.STUDENT, "只有学生身份可以报名比赛");
        // 锁定比赛行后再校验名额，避免并发报名同时通过校验。
        Competition competition = competitionRepository.findByIdForUpdate(contestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "比赛不存在"));
        if (competition.getRegistrationDeadline() != null
                && competition.getRegistrationDeadline().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "报名已截止");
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
            throw new ApiException(HttpStatus.BAD_REQUEST, "名额已满");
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
        requireRole(userId, ContestRole.STUDENT, "只有学生身份可以取消报名");
        Competition competition = requireCompetition(contestId);
        if (competition.getRegistrationDeadline() != null
                && competition.getRegistrationDeadline().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "报名已截止，无法取消报名");
        }
        ContestRegistration registration = registrationRepository
                .findByContestIdAndUserId(contestId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "尚未报名该比赛"));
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
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "比赛不存在"));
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
                competition == null ? "比赛已下架" : competition.getTitle(),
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
            return "未知用户";
        }
        if (userId == 0L) {
            return SYSTEM_ORGANIZER_NAME;
        }
        return userRepository.findUserById(userId)
                .map(user -> firstNonBlank(user.getNickname(), user.getUsername(), user.getEmail()))
                .orElse("用户#" + userId);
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