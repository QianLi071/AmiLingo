package com.amilingo.platform.module.career.bootstrap;

import com.amilingo.platform.module.career.entity.JobPosting;
import com.amilingo.platform.module.career.enums.InternshipKind;
import com.amilingo.platform.module.career.enums.JobRegion;
import com.amilingo.platform.module.career.enums.JobType;
import com.amilingo.platform.module.career.repository.JobPostingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.Map;

/** Synchronizes bundled, publicly sourced jobs using the official URL as identity and source key as sync scope. */
@Component
@ConditionalOnProperty(name = "career.seed.enabled", havingValue = "true", matchIfMissing = true)
public class JobPostingSeedLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(JobPostingSeedLoader.class);
    private static final List<String> SEED_RESOURCES = List.of(
            "career/job-postings.crawled.json",
            "career/job-postings.imported.json");

    private final JobPostingRepository repository;
    private final ObjectMapper objectMapper;

    public JobPostingSeedLoader(JobPostingRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        for (String seedResource : SEED_RESOURCES) {
            ClassPathResource resource = new ClassPathResource(seedResource);
            if (!resource.exists()) {
                log.warn("Career seed resource {} was not found; skipped", seedResource);
                continue;
            }
            try (InputStream input = resource.getInputStream()) {
                int synchronizedCount = importFrom(input);
                log.info("Career job seed {} completed: {} posting(s) synchronized", seedResource, synchronizedCount);
            }
        }
    }

    int importFrom(InputStream input) throws IOException {
        JsonNode postingsNode = objectMapper.readTree(input).path("postings");
        if (!postingsNode.isArray()) {
            throw new IOException("Career seed file must contain a postings array");
        }

        List<JobPosting> synchronizedPostings = new ArrayList<>();
        Set<String> urlsInFile = new HashSet<>();
        Map<String, Set<String>> urlsBySource = new LinkedHashMap<>();
        for (JsonNode node : postingsNode) {
            String officialUrl = requiredText(node, "officialUrl");
            if (!urlsInFile.add(officialUrl)) {
                continue;
            }
            String sourceKey = requiredText(node, "sourceKey");
            urlsBySource.computeIfAbsent(sourceKey, ignored -> new HashSet<>()).add(officialUrl);
            JobPosting posting = repository.findByOfficialUrl(officialUrl)
                    .orElseGet(JobPosting::new);
            apply(node, officialUrl, sourceKey, posting);
            synchronizedPostings.add(posting);
        }
        if (!synchronizedPostings.isEmpty()) {
            repository.saveAll(synchronizedPostings);
        }
        List<JobPosting> removedFromSeed = new ArrayList<>();
        urlsBySource.forEach((sourceKey, currentUrls) -> repository.findAllBySourceKey(sourceKey).stream()
                .filter(JobPosting::isActive)
                .filter(posting -> !currentUrls.contains(posting.getOfficialUrl()))
                .forEach(posting -> {
                    posting.setActive(false);
                    removedFromSeed.add(posting);
                }));
        if (!removedFromSeed.isEmpty()) {
            repository.saveAll(removedFromSeed);
        }
        return synchronizedPostings.size();
    }

    private void apply(JsonNode node, String officialUrl, String sourceKey, JobPosting posting) throws IOException {
        posting.setCompanyName(requiredText(node, "companyName"));
        posting.setPositionTitle(requiredText(node, "positionTitle"));
        posting.setRegion(parseEnum(JobRegion.class, requiredText(node, "region"), "region"));
        posting.setJobType(parseEnum(JobType.class, requiredText(node, "jobType"), "jobType"));
        String internshipKind = optionalText(node, "internshipKind");
        posting.setInternshipKind(internshipKind == null ? null : parseEnum(InternshipKind.class, internshipKind, "internshipKind"));
        posting.setRecruitBatch(optionalText(node, "recruitBatch"));
        posting.setIndustry(optionalText(node, "industry"));
        posting.setLocation(optionalText(node, "location"));
        posting.setDescription(requiredText(node, "description"));
        posting.setRequirements(optionalText(node, "requirements"));
        posting.setApplicationDeadline(optionalDate(node, "applicationDeadline"));
        posting.setOfficialUrl(officialUrl);
        posting.setSourceKey(sourceKey);
        posting.setSourceName(requiredText(node, "sourceName"));
        posting.setActive(node.path("active").asBoolean(true));
    }

    private String requiredText(JsonNode node, String field) throws IOException {
        String value = optionalText(node, field);
        if (value == null || value.isBlank()) {
            throw new IOException("Career seed posting is missing required field: " + field);
        }
        return value;
    }

    private String optionalText(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String text = value.asText().trim();
        return text.isEmpty() ? null : text;
    }

    private LocalDate optionalDate(JsonNode node, String field) throws IOException {
        String value = optionalText(node, field);
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (RuntimeException exception) {
            throw new IOException("Career seed field " + field + " must use YYYY-MM-DD", exception);
        }
    }

    private <E extends Enum<E>> E parseEnum(Class<E> enumType, String value, String field) throws IOException {
        try {
            return Enum.valueOf(enumType, value);
        } catch (IllegalArgumentException exception) {
            throw new IOException("Unsupported career seed value for " + field + ": " + value, exception);
        }
    }
}
