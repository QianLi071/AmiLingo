package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiReportRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/** Generates a formal competition announcement with the DeepSeek chat API. */
@Service
public class ContestAiService {

    private static final String SYSTEM_PROMPT = """
            You are the editorial assistant for AmiLingo's contest area.
            You write polished, formal, and welcoming competition announcements in English.
            Keep every fact consistent with the provided information, and never invent details.
            """;

    private final RestClient client;
    private final String apiKey;
    private final String defaultModel;
    private final List<String> models;

    public ContestAiService(
            @Value("${contest.ai.api-key:}") String apiKey,
            @Value("${contest.ai.base-url:https://api.deepseek.com}") String baseUrl,
            @Value("${contest.ai.model:deepseek-chat}") String defaultModel,
            @Value("${contest.ai.models:deepseek-chat,deepseek-reasoner}") String modelsCsv) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.defaultModel = defaultModel == null ? "deepseek-chat" : defaultModel.trim();
        this.models = Arrays.stream(modelsCsv.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .distinct()
                .toList();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(120_000);
        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    /** Returns a long-form, report-style announcement. */
    public String generateReport(AiReportRequest request) {
        if (apiKey.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "AI report generation is not configured. Please set DEEPSEEK_API_KEY.");
        }

        String model = resolveModel(request.model());
        // Reasoning models spend tokens on the reasoning trace, so they need a larger budget.
        boolean reasoningModel = model.contains("reasoner");
        Map<String, Object> payload = new HashMap<>();
        payload.put("model", model);
        payload.put("messages", List.of(
                Map.of("role", "system", "content", SYSTEM_PROMPT),
                Map.of("role", "user", "content", userPrompt(request))
        ));
        payload.put("max_tokens", reasoningModel ? 8000 : 2200);
        if (!reasoningModel) {
            payload.put("temperature", 0.7);
        }

        try {
            Map<?, ?> response = client.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            String content = extractContent(response);
            if (content == null || content.isBlank()) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "The AI service returned an empty report.");
            }
            return content.trim();
        } catch (ApiException exception) {
            throw exception;
        } catch (RestClientResponseException exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "AI service request failed (" + exception.getStatusCode().value() + ").");
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI service is temporarily unavailable.");
        }
    }

    /** Models the UI is allowed to select. */
    public List<String> availableModels() {
        return models;
    }

    public String defaultModel() {
        return defaultModel;
    }

    private String resolveModel(String requested) {
        if (requested == null || requested.isBlank()) {
            return defaultModel;
        }
        String candidate = requested.trim();
        if (!models.contains(candidate)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported AI model: " + candidate);
        }
        return candidate;
    }

    private String userPrompt(AiReportRequest request) {
        StringJoiner facts = new StringJoiner("\n");
        facts.add("Title: " + request.title());
        facts.add("Category: " + valueOrNone(request.category()));
        facts.add("Organizer: " + valueOrNone(request.organizer()));
        facts.add("Location: " + valueOrNone(request.location()));
        facts.add("Competition date: " + valueOrNone(request.contestDate()));
        facts.add("Registration deadline: " + valueOrNone(request.registrationDeadline()));
        facts.add("Capacity: " + (request.capacity() == null ? "Unlimited" : request.capacity() + " participants"));
        facts.add("Contact: " + valueOrNone(request.contact()));
        facts.add("Short description: " + valueOrNone(request.description()));

        return """
                Write a complete competition announcement in report style using ONLY the facts below.

                Requirements:
                - 600-900 words, formal and warm, with courteous opening and closing remarks.
                - Use short paragraphs and clear section headings: Overview, Theme and Format, Schedule,
                  Registration, Contact, and Closing.
                - Include every provided date, venue, capacity, and contact detail exactly as given.
                - Do not invent prizes, fees, eligibility rules, or organizations that are not provided.
                - Output plain text only (no markdown symbols, no tables).

                Facts:
                """ + facts;
    }

    private String valueOrNone(Object value) {
        if (value == null) {
            return "Not provided";
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? "Not provided" : text;
    }

    private String extractContent(Map<?, ?> response) {
        if (response == null) {
            return null;
        }
        Object choices = response.get("choices");
        if (!(choices instanceof List<?> list) || list.isEmpty()) {
            return null;
        }
        Object first = list.get(0);
        if (!(first instanceof Map<?, ?> firstChoice)) {
            return null;
        }
        Object message = firstChoice.get("message");
        if (!(message instanceof Map<?, ?> messageMap)) {
            return null;
        }
        Object content = messageMap.get("content");
        return content instanceof String text ? text : null;
    }
}