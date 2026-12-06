package com.amilingo.platform.module.career.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.dto.response.ScreeningExtractionView;
import com.amilingo.platform.module.career.dto.response.ScreeningExtractionView.ImageNote;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Reads job-platform, registry and chat screenshots into the interview-check form fields. */
@Service
public class ScreeningImageService {

    private static final Set<String> REGIONS = Set.of("MAINLAND_CHINA", "HONG_KONG", "MACAO");

    static final String PROMPT = """
            You read screenshots for a job-scam checker used by students. The screenshots may show a job platform posting
            (e.g. BOSS Zhipin, Liepin, 51job, JobsDB), a company profile page, a Tianyancha or Qichacha registry page,
            a chat with HR, company photos, or social media posts. Most text will be Chinese.

            Extract only what is visible. Never guess: leave a field null when it is not shown.
            Write every text field ONLY as an English translation, never with the original Chinese next to it
            (e.g. jobTitle "Marketing Promotion Specialist", not "市场推广专员 (Marketing Promotion Specialist)").
            The only exception is companyName, which stays exactly as shown.
            Ignore general tips, tutorials or captions in the screenshots; extract facts about this company and job only.

            Return exactly one JSON object with these fields (all optional):
            {
              "companyName": "as shown",
              "region": "MAINLAND_CHINA | HONG_KONG | MACAO, only if clear (Tianyancha/Qichacha or CNY means MAINLAND_CHINA)",
              "headcount": <integer; for a range such as 0-20 people use the upper bound>,
              "address": "office address as shown",
              "residentialAddress": <true if the address is clearly a residential building or flat, e.g. contains 小区, 公寓, 住宅, 花园 with a room number; otherwise null>,
              "logoBlackAndWhite": <true or false only if a logo is visible>,
              "hasCompanyDescription": <false if a company profile is shown with no description; true if it has one; else null>,
              "registeredCapitalCny": <number in CNY; 1000万 = 10000000>,
              "paidInCapitalCny": <number in CNY>,
              "insuredEmployees": <integer, the most recent year shown>,
              "foundedDate": "YYYY-MM-DD",
              "lawsuitCount": <integer total of lawsuits or legal cases>,
              "businessAbnormality": <true if business abnormality or administrative penalty count is above 0>,
              "frequentOwnershipChanges": <true if many changes of legal representative or shareholders are shown>,
              "jobTitle": "...", "salary": "as shown, e.g. 15-30K",
              "jobDescription": "requirements and duties, translated",
              "companyPhotos": "what the company photos show",
              "hrReviews": "reviews about the HR or company on the platform, translated",
              "hrMessages": "the chat with HR, line by line, prefixed with HR: or Me:, translated",
              "onlineReviews": "social media posts about the company, translated",
              "otherNotes": "anything else relevant to the rules, translated",
              "images": [ { "index": <1-based>, "kind": "job posting | company profile | registry | HR chat | photos | social media | other",
                            "readable": <true|false>, "note": "one line, e.g. blurry, cropped, not job related" } ]
            }
            """;

    private final CareerVisionClient visionClient;
    private final ObjectMapper objectMapper;

    public ScreeningImageService(CareerVisionClient visionClient, ObjectMapper objectMapper) {
        this.visionClient = visionClient;
        this.objectMapper = objectMapper;
    }

    public ScreeningExtractionView read(List<String> images) {
        String json = visionClient.readImages(PROMPT,
                "Read these " + images.size() + " screenshot(s) and return the JSON object.", images);
        ScreeningExtractionView raw;
        try {
            raw = objectMapper.readValue(json, ScreeningExtractionView.class);
        } catch (RuntimeException exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The screenshots could not be read. Please type the details instead.");
        }
        ScreeningExtractionView clean = sanitize(raw, images.size());
        if (isEmpty(clean)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "No job or company details were found in these screenshots. Please type the details instead.");
        }
        return clean;
    }

    /** Drops impossible values so the form only receives plausible facts. */
    static ScreeningExtractionView sanitize(ScreeningExtractionView r, int imageCount) {
        return new ScreeningExtractionView(
                text(r.companyName(), 128),
                r.region() != null && REGIONS.contains(r.region().trim().toUpperCase()) ? r.region().trim().toUpperCase() : null,
                nonNegative(r.headcount()),
                text(r.address(), 300),
                r.residentialAddress(), r.logoBlackAndWhite(), r.hasCompanyDescription(),
                nonNegative(r.registeredCapitalCny()), nonNegative(r.paidInCapitalCny()),
                nonNegative(r.insuredEmployees()),
                date(r.foundedDate()),
                nonNegative(r.lawsuitCount()),
                r.businessAbnormality(), r.frequentOwnershipChanges(),
                text(r.jobTitle(), 128), text(r.salary(), 64), text(r.jobDescription(), 10000),
                text(r.companyPhotos(), 2000), text(r.hrReviews(), 3000), text(r.hrMessages(), 6000),
                text(r.onlineReviews(), 6000), text(r.otherNotes(), 3000),
                r.images() == null ? List.of() : r.images().stream().filter(Objects::nonNull)
                        .filter(n -> n.index() != null && n.index() >= 1 && n.index() <= imageCount)
                        .map(n -> new ImageNote(n.index(), text(n.kind(), 40), n.readable(), text(n.note(), 200)))
                        .toList());
    }

    static boolean isEmpty(ScreeningExtractionView v) {
        return java.util.stream.Stream.of(v.companyName(), v.headcount(), v.address(), v.residentialAddress(), v.logoBlackAndWhite(),
                v.hasCompanyDescription(), v.registeredCapitalCny(), v.paidInCapitalCny(), v.insuredEmployees(), v.foundedDate(),
                v.lawsuitCount(), v.businessAbnormality(), v.frequentOwnershipChanges(), v.jobTitle(), v.salary(), v.jobDescription(),
                v.companyPhotos(), v.hrReviews(), v.hrMessages(), v.onlineReviews(), v.otherNotes()).allMatch(Objects::isNull);
    }

    private static String text(String value, int limit) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.trim();
        return trimmed.length() > limit ? trimmed.substring(0, limit) : trimmed;
    }

    private static Integer nonNegative(Integer value) {
        return value == null || value < 0 ? null : value;
    }

    private static BigDecimal nonNegative(BigDecimal value) {
        return value == null || value.signum() < 0 ? null : value;
    }

    private static String date(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            LocalDate parsed = LocalDate.parse(value.trim());
            return parsed.isAfter(LocalDate.now()) ? null : parsed.toString();
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
