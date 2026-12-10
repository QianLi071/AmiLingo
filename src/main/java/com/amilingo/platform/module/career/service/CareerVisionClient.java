package com.amilingo.platform.module.career.service;

import com.amilingo.platform.common.exceptions.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads screenshots with DeepSeek's vision-capable model (https://api-docs.deepseek.com/guides/vision/).
 * The shared AiGateway only accepts text, so the career module calls the same DeepSeek account directly,
 * reusing the existing ai.deepseek.* settings. Images are sent once and never stored.
 */
@Component
public class CareerVisionClient {

    private final ObjectMapper objectMapper;
    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public CareerVisionClient(ObjectMapper objectMapper,
                              @Value("${ai.deepseek.base-url:https://api.deepseek.com}") String baseUrl,
                              @Value("${ai.deepseek.api-key:}") String apiKey,
                              @Value("${CAREER_VISION_MODEL:deepseek-flash}") String model) {
        this.objectMapper = objectMapper;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.apiKey = apiKey;
        this.model = model;
    }

    /** Sends the prompt plus images and returns the model's JSON text. */
    public String readImages(String systemPrompt, String userText, List<String> dataUrls) {
        return readImages(systemPrompt, userText, dataUrls, 4096);
    }

    /** Same as {@link #readImages(String, String, List)} with a smaller output budget for quick extraction tasks. */
    public String readImages(String systemPrompt, String userText, List<String> dataUrls, int maxTokens) {
        requireKey();
        List<Object> content = new ArrayList<>();
        content.add(Map.of("type", "text", "text", userText));
        for (String url : dataUrls) {
            content.add(Map.of("type", "image_url", "image_url", Map.of("url", url)));
        }
        return chat(systemPrompt, content, maxTokens);
    }

    /**
     * Reads a PDF or Word document through the DeepSeek Files API (https://api-docs.deepseek.com/guides/files_api/):
     * the file is uploaded with a one-hour expiry, referenced by file_id, then deleted.
     */
    public String readDocument(String systemPrompt, String userText, String fileName, byte[] bytes) {
        requireKey();
        String fileId = upload(fileName, bytes);
        try {
            List<Object> content = List.of(Map.of("type", "file", "file_id", fileId), Map.of("type", "text", "text", userText));
            return chat(systemPrompt, content, 4096);
        } finally {
            delete(fileId);
        }
    }

    /**
     * Extracts document text with DeepSeek's stateless OCR endpoint. This is more reliable for offer
     * extraction than asking the chat model to infer whether an uploaded document contains text.
     */
    public String readDocumentText(String fileName, byte[] bytes) {
        requireKey();
        String boundary = "----AmiLingo" + java.util.UUID.randomUUID();
        String safeName = fileName == null ? "document" : fileName.replaceAll("[\\r\\n\"]", "_");
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        java.util.function.Consumer<String> text = s -> out.writeBytes(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        text.accept("--" + boundary + "\r\nContent-Disposition: form-data; name=\"purpose\"\r\n\r\ntext_recognition\r\n");
        text.accept("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + safeName
                + "\"\r\nContent-Type: application/octet-stream\r\n\r\n");
        out.writeBytes(bytes);
        text.accept("\r\n--" + boundary + "--\r\n");
        try {
            HttpResponse<String> response = client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/v1/tools/ocr"))
                    .timeout(Duration.ofSeconds(150))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
                    .build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new ApiException(HttpStatus.BAD_GATEWAY,
                        "The document could not be read (HTTP " + response.statusCode() + "). Paste the text instead.");
            }
            StringBuilder result = new StringBuilder();
            for (JsonNode page : objectMapper.readTree(response.body()).path("pages")) {
                String pageText = page.path("text").asString().trim();
                if (!pageText.isBlank()) {
                    if (!result.isEmpty()) result.append("\n\n");
                    result.append(pageText);
                }
            }
            if (result.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_GATEWAY,
                        "The document contains no readable text. Upload a clearer file or paste the text instead.");
            }
            return result.toString();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Reading the document was interrupted. Please try again.");
        } catch (ApiException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The document reader is unavailable right now. Paste the text instead.");
        }
    }

    private void requireKey() {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Reading files needs a DeepSeek API key (DEEPSEEK_API_KEY). Please type the details instead.");
        }
    }

    private String upload(String fileName, byte[] bytes) {
        String boundary = "----AmiLingo" + java.util.UUID.randomUUID();
        String safeName = fileName == null ? "document" : fileName.replaceAll("[\\r\\n\"]", "_");
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        java.util.function.Consumer<String> text = s -> out.writeBytes(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        for (String[] field : new String[][]{{"purpose", "text_recognition"}, {"expires_after[anchor]", "created_at"}, {"expires_after[seconds]", "3600"}}) {
            text.accept("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + field[0] + "\"\r\n\r\n" + field[1] + "\r\n");
        }
        text.accept("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + safeName
                + "\"\r\nContent-Type: application/octet-stream\r\n\r\n");
        out.writeBytes(bytes);
        text.accept("\r\n--" + boundary + "--\r\n");
        try {
            HttpResponse<String> response = client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/files"))
                    .timeout(Duration.ofSeconds(150))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
                    .build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "The document could not be parsed (HTTP " + response.statusCode() + "). Paste the text instead.");
            }
            String id = objectMapper.readTree(response.body()).path("id").asString();
            if (id == null || id.isBlank()) throw new ApiException(HttpStatus.BAD_GATEWAY, "The document could not be parsed. Paste the text instead.");
            return id;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Uploading the document was interrupted. Please try again.");
        } catch (IOException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The document reader is unavailable right now. Paste the text instead.");
        }
    }

    private void delete(String fileId) {
        try {
            client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/files/" + fileId)).timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + apiKey).DELETE().build(), HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
            // The upload already expires after one hour.
            if (ignored instanceof InterruptedException) Thread.currentThread().interrupt();
        }
    }

    private String chat(String systemPrompt, List<Object> content, int maxTokens) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", List.of(Map.of("role", "system", "content", systemPrompt), Map.of("role", "user", "content", content)));
        body.put("response_format", Map.of("type", "json_object"));
        body.put("temperature", 0.1);
        body.put("max_tokens", Math.max(256, Math.min(maxTokens, 4096)));

        HttpResponse<String> response;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofSeconds(120))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Reading the screenshots was interrupted. Please try again.");
        } catch (IOException | RuntimeException exception) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The screenshot reader is unavailable right now. Please type the details instead.");
        }
        if (response.statusCode() != 200) {
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "The screenshot reader returned an error (HTTP " + response.statusCode() + "). Please type the details instead.");
        }
        try {
            JsonNode text = objectMapper.readTree(response.body()).path("choices").path(0).path("message").path("content");
            String value = text.isMissingNode() ? "" : text.asString().trim();
            if (value.startsWith("```")) {
                value = value.replaceFirst("^```(?:json)?\\s*", "").replaceFirst("\\s*```$", "");
            }
            if (value.isBlank()) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "The screenshots could not be read. Please type the details instead.");
            }
            return value;
        } catch (ApiException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The screenshot reader returned an unreadable response. Please type the details instead.");
        }
    }
}
