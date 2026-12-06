package com.amilingo.platform.module.career.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.dto.response.JobDescriptionExtractionView;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

/** Reads arbitrary job-posting screenshots for the AI resume workflow. */
@Service
public class JobDescriptionImageService {

    static final String PROMPT = """
            Read screenshots of a job posting. Extract only visible facts and never invent missing details.
            Translate the result into English, except that the company name may stay in its original form.
            Combine duties, qualifications, skills, location and employment type into one concise but complete jobDescription.
            Return exactly one JSON object:
            {"companyName":"", "jobTitle":"", "jobDescription":""}
            Use an empty string for a field that is not visible. Do not add commentary.
            """;

    private final CareerVisionClient visionClient;
    private final ObjectMapper objectMapper;

    public JobDescriptionImageService(CareerVisionClient visionClient, ObjectMapper objectMapper) {
        this.visionClient = visionClient;
        this.objectMapper = objectMapper;
    }

    public JobDescriptionExtractionView read(List<String> images) {
        String json = visionClient.readImages(PROMPT,
                "Extract the job title and full job description from these screenshots.", images, 1400);
        try {
            JobDescriptionExtractionView raw = objectMapper.readValue(json, JobDescriptionExtractionView.class);
            JobDescriptionExtractionView clean = new JobDescriptionExtractionView(
                    text(raw.companyName(), 128), text(raw.jobTitle(), 128), text(raw.jobDescription(), 10000));
            if (clean.jobDescription() == null) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT,
                        "No readable job description was found. Upload a clearer screenshot or paste the text instead.");
            }
            return clean;
        } catch (ApiException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "The job screenshot could not be read. Paste the job description instead.");
        }
    }

    private static String text(String value, int limit) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.trim();
        return trimmed.length() > limit ? trimmed.substring(0, limit) : trimmed;
    }
}
