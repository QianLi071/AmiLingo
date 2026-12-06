package com.amilingo.platform.module.career.service;

import com.amilingo.platform.module.career.dto.response.JobDatasetMetadataView;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Service
public class JobDatasetMetadataService {

    private static final String DATASET_RESOURCE = "career/job-postings.crawled.json";
    private static final String IMPORTED_RESOURCE = "career/job-postings.imported.json";
    private final ObjectMapper objectMapper;

    public JobDatasetMetadataService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public JobDatasetMetadataView get() {
        ClassPathResource resource = new ClassPathResource(DATASET_RESOURCE);
        try (InputStream input = resource.getInputStream()) {
            JobDatasetMetadataView crawled = read(input);
            return new JobDatasetMetadataView(crawled.crawledAt(), crawled.auditedAt(),
                    crawled.sourcePostingCount() + importedCount(), crawled.notice(), crawled.warnings());
        } catch (IOException exception) {
            return new JobDatasetMetadataView(null, null, 0,
                    "Job data update time is unavailable. Please verify the latest details on the employer website.", List.of("metadata unavailable"));
        }
    }

    /** Postings from the spreadsheet import file, counted by their real array length. */
    private int importedCount() {
        ClassPathResource imported = new ClassPathResource(IMPORTED_RESOURCE);
        if (!imported.exists()) return 0;
        try (InputStream input = imported.getInputStream()) {
            JsonNode postings = objectMapper.readTree(input).path("postings");
            return postings.isArray() ? postings.size() : 0;
        } catch (IOException exception) {
            return 0;
        }
    }

    JobDatasetMetadataView read(InputStream input) throws IOException {
        JsonNode root = objectMapper.readTree(input);
        List<String> warnings = new ArrayList<>();
        JsonNode warningNodes = root.path("warnings");
        if (warningNodes.isArray()) {
            for (JsonNode warning : warningNodes) {
                if (!warning.asText().isBlank()) warnings.add(warning.asText());
            }
        }
        return new JobDatasetMetadataView(
                text(root.path("crawledAt")),
                text(root.path("audit").path("auditedAt")),
                root.path("count").asInt(0),
                text(root.path("notice")),
                List.copyOf(warnings)
        );
    }

    private String text(JsonNode node) {
        if (node.isMissingNode() || node.isNull()) return null;
        String value = node.asText().trim();
        return value.isEmpty() ? null : value;
    }
}
