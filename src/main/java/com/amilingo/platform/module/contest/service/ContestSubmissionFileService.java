package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.common.util.Snowflake;
import com.amilingo.platform.module.contest.dto.ContestDtos.SubmissionFileView;
import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.entity.ContestSubmission;
import com.amilingo.platform.module.contest.entity.ContestSubmissionFile;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
import com.amilingo.platform.module.contest.repository.ContestJudgeAssignmentRepository;
import com.amilingo.platform.module.contest.repository.ContestSubmissionFileRepository;
import com.amilingo.platform.module.contest.repository.ContestSubmissionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 竞赛作品附件上传、预览与删除。 */
@Service
public class ContestSubmissionFileService {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final int MAX_FILES_PER_SUBMISSION = 5;
    private static final long MAX_TOTAL_BYTES = 50L * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "image/webp",
            "image/gif",
            "text/plain",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    );

    private final ContestSubmissionFileRepository fileRepository;
    private final ContestSubmissionRepository submissionRepository;
    private final CompetitionRepository competitionRepository;
    private final ContestJudgeAssignmentRepository judgeAssignmentRepository;
    private final Path uploadRoot;

    public ContestSubmissionFileService(ContestSubmissionFileRepository fileRepository,
                                        ContestSubmissionRepository submissionRepository,
                                        CompetitionRepository competitionRepository,
                                        ContestJudgeAssignmentRepository judgeAssignmentRepository,
                                        @Value("${contest.upload.dir:uploads/contest}") String uploadDir) {
        this.fileRepository = fileRepository;
        this.submissionRepository = submissionRepository;
        this.competitionRepository = competitionRepository;
        this.judgeAssignmentRepository = judgeAssignmentRepository;
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Transactional
    public SubmissionFileView upload(Long userId, Long submissionId, MultipartFile file) {
        ContestSubmission submission = requireSubmission(submissionId);
        requireOwner(submission, userId);
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please choose a file to upload.");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Files cannot exceed 10 MB.");
        }
        requireEditable(submission);
        List<ContestSubmissionFile> existing =
                fileRepository.findBySubmissionIdOrderByCreatedAtAsc(submissionId);
        if (existing.size() >= MAX_FILES_PER_SUBMISSION) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Each submission can have at most " + MAX_FILES_PER_SUBMISSION + " attachments.");
        }
        long totalBytes = existing.stream().mapToLong(item -> item.getSize() == null ? 0 : item.getSize()).sum();
        if (totalBytes + file.getSize() > MAX_TOTAL_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Total attachments cannot exceed 50 MB.");
        }
        String contentType = file.getContentType() == null
                ? null
                : file.getContentType().split(";")[0].trim().toLowerCase(Locale.ROOT);
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Unsupported file type. Use PDF, image, text, Word or PowerPoint files.");
        }
        if (!matchesSignature(contentType, file)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "File content does not match its declared type.");
        }
        String originalName = sanitizeName(file.getOriginalFilename());
        String extension = extensionOf(originalName);
        String storedName = submissionId + "-" + Snowflake.nextId() + extension;
        try {
            Files.createDirectories(uploadRoot);
            Path target = uploadRoot.resolve(storedName).normalize();
            if (!target.startsWith(uploadRoot)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid file path.");
            }
            try (var stream = file.getInputStream()) {
                Files.copy(stream, target, StandardCopyOption.REPLACE_EXISTING);
            }
            ContestSubmissionFile saved = fileRepository.save(ContestSubmissionFile.builder()
                    .submissionId(submissionId)
                    .originalName(originalName)
                    .contentType(contentType)
                    .size(file.getSize())
                    .storagePath(target.toString())
                    .build());
            return toView(saved);
        } catch (IOException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to store the uploaded file.");
        }
    }

    @Transactional(readOnly = true)
    public List<SubmissionFileView> list(Long userId, Long submissionId) {
        ContestSubmission submission = requireSubmission(submissionId);
        requireAccess(submission, userId);
        return fileRepository.findBySubmissionIdOrderByCreatedAtAsc(submissionId).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public FileDownload download(Long userId, Long fileId) {
        ContestSubmissionFile file = fileRepository.findById(fileId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "File not found."));
        ContestSubmission submission = requireSubmission(file.getSubmissionId());
        requireAccess(submission, userId);
        Path path = Paths.get(file.getStoragePath());
        if (!Files.exists(path)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "The stored file is missing.");
        }
        return new FileDownload(new FileSystemResource(path), file.getContentType(), file.getOriginalName());
    }

    @Transactional
    public void delete(Long userId, Long fileId) {
        ContestSubmissionFile file = fileRepository.findById(fileId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "File not found."));
        ContestSubmission submission = requireSubmission(file.getSubmissionId());
        requireOwner(submission, userId);
        requireEditable(submission);
        try {
            Files.deleteIfExists(Paths.get(file.getStoragePath()));
        } catch (IOException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to delete the stored file.");
        }
        fileRepository.delete(file);
    }

    private ContestSubmission requireSubmission(Long submissionId) {
        return submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Submission not found."));
    }

    /** 作品附件只能在截止前、结果发布前增删。 */
    private Competition requireEditable(ContestSubmission submission) {
        Competition competition = competitionRepository.findById(submission.getContestId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Competition not found."));
        if (competition.isResultsPublished()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Results are published; attachments are locked.");
        }
        if (competition.getSubmissionDeadline() != null
                && competition.getSubmissionDeadline().isBefore(java.time.LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The submission deadline has passed.");
        }
        return competition;
    }

    /** 简单文件头校验，避免仅依赖客户端声明的 Content-Type。 */
    private boolean matchesSignature(String contentType, MultipartFile file) {
        byte[] header = new byte[12];
        int read;
        try (var stream = file.getInputStream()) {
            read = stream.read(header);
        } catch (IOException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unable to read the uploaded file.");
        }
        if (read < 4) {
            return false;
        }
        return switch (contentType) {
            case "application/pdf" -> header[0] == '%' && header[1] == 'P'
                    && header[2] == 'D' && header[3] == 'F';
            case "image/png" -> (header[0] & 0xFF) == 0x89 && header[1] == 'P'
                    && header[2] == 'N' && header[3] == 'G';
            case "image/jpeg" -> (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF;
            case "image/gif" -> header[0] == 'G' && header[1] == 'I' && header[2] == 'F'
                    && header[3] == '8';
            case "image/webp" -> read >= 12 && header[0] == 'R' && header[1] == 'I'
                    && header[2] == 'F' && header[3] == 'F'
                    && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
            case "text/plain" -> true;
            case "application/msword", "application/vnd.ms-powerpoint" ->
                    (header[0] & 0xFF) == 0xD0 && (header[1] & 0xFF) == 0xCF
                            && (header[2] & 0xFF) == 0x11 && (header[3] & 0xFF) == 0xE0;
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                 "application/vnd.openxmlformats-officedocument.presentationml.presentation" ->
                    header[0] == 'P' && header[1] == 'K' && header[2] == 3 && header[3] == 4;
            default -> false;
        };
    }

    private void requireOwner(ContestSubmission submission, Long userId) {
        if (!submission.getUserId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the submitter can manage these files.");
        }
    }

    private void requireAccess(ContestSubmission submission, Long userId) {
        if (submission.getUserId().equals(userId)) {
            return;
        }
        Competition competition = competitionRepository.findById(submission.getContestId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Competition not found."));
        if (competition.getCreatedBy().equals(userId)) {
            return;
        }
        if (judgeAssignmentRepository.existsByContestIdAndJudgeUserId(
                submission.getContestId(), userId)) {
            return;
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "You cannot access this file.");
    }

    private SubmissionFileView toView(ContestSubmissionFile file) {
        return new SubmissionFileView(
                String.valueOf(file.getId()),
                file.getOriginalName(),
                file.getContentType(),
                file.getSize(),
                "/api/v1/contest/files/" + file.getId(),
                file.getCreatedAt());
    }

    private String sanitizeName(String name) {
        if (name == null || name.isBlank()) {
            return "attachment";
        }
        String cleaned = name.replace('\\', '_').replace('/', '_').trim();
        return cleaned.length() > 255 ? cleaned.substring(cleaned.length() - 255) : cleaned;
    }

    private String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        String extension = name.substring(dot).toLowerCase(Locale.ROOT);
        return extension.length() > 12 ? "" : extension;
    }

    /** 下载结果：资源、内容类型与原始文件名。 */
    public record FileDownload(Resource resource, String contentType, String fileName) {
    }
}