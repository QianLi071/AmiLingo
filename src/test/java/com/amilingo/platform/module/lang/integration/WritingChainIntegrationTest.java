package com.amilingo.platform.module.lang.integration;

import com.amilingo.platform.infra.ai.AiGateway;
import com.amilingo.platform.module.lang.ai.EssayVectorStore;
import com.amilingo.platform.module.lang.ai.WritingScorer;
import com.amilingo.platform.module.lang.dto.request.WritingGradeRequest;
import com.amilingo.platform.module.lang.dto.response.WritingGradeResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration test for the writing-grading chain using stubs and drivers.
 *
 * <p>No Spring context, database, or network is involved. The unstable lower-level
 * dependencies (llama-server 8081/8082) are replaced by {@link StubAiGateway}, while
 * {@link IntegrationDriver} and {@link VectorStoreDriver} stand in for the upper-layer
 * callers. Both top-down (stub) and bottom-up (driver) strategies are exercised.</p>
 *
 * <p>{@code PythonAiGateway} calls llama-server directly and {@code EssayVectorStore}
 * is a concrete class, so the stub here extends that class rather than implementing
 * an interface.</p>
 */
class WritingChainIntegrationTest {

    private static final String SUGGESTION_MARKER = "你是大学英语四六级写作辅导老师，对作文逐句批改";

    private static final String GRADE_JSON = """
            {
              "scores": {
                "content": 13.0, "structure": 13.0, "logic": 13.0, "grammar": 12.5,
                "vocabulary": 13.0, "sentence_variety": 12.5, "naturalness": 13.0,
                "template_trace": 13.0
              },
              "total_score": 13.0,
              "band": "13-15档",
              "band_comment": "切题，表达思想清楚",
              "dimension_comments": {"content": "切题充分", "grammar": "少量小错"},
              "overall_comment": "整体完成度较高",
              "next_actions": ["增加复杂句式", "注意连接词多样性"]
            }
            """;

    private static final String SUGGESTION_JSON = """
            {
              "sentences": [
                {"index": 1, "original": "Reading is good.", "issues": ["表达过于简单"],
                 "revised": "Reading broadens the mind.", "comment": "可补充具体收益"}
              ],
              "summary": "整体建议：增加论证细节"
            }
            """;

    private static final String SAMPLE_ESSAY_CONTENT =
            "Reading books has shaped the way I understand the world and the people around me.";

    // ------------------------------------------------------------------
    // Stub (top-down): replaces the AI gateway and the vector store
    // ------------------------------------------------------------------

    /** Minimal AiGateway stub: dispatches canned JSON by prompt, records call parameters. */
    static class StubAiGateway implements AiGateway {
        int chatJsonUserCalls;
        double lastTemperature = -1;
        int lastMaxTokens = -1;
        final List<String> prompts = new ArrayList<>();
        boolean failGradingRound;
        double similarityValue = 0.93;

        @Override
        public String chat(String systemPrompt, String userPrompt) {
            throw new UnsupportedOperationException("not used by the grading chain");
        }

        @Override
        public <T> T chatJson(String systemPrompt, String userPrompt, Class<T> responseType) {
            throw new UnsupportedOperationException("not used by the grading chain");
        }

        @Override
        public String chatJsonUser(String userPrompt, double temperature, int maxTokens) {
            chatJsonUserCalls++;
            lastTemperature = temperature;
            lastMaxTokens = maxTokens;
            prompts.add(userPrompt);
            boolean suggestionRound = userPrompt.contains(SUGGESTION_MARKER);
            if (failGradingRound && !suggestionRound) {
                throw new IllegalStateException("8081 Gemma unavailable");
            }
            return suggestionRound ? SUGGESTION_JSON : GRADE_JSON;
        }

        @Override
        public List<float[]> embed(List<String> texts) {
            List<float[]> vectors = new ArrayList<>();
            for (String ignored : texts) {
                vectors.add(new float[]{1.0f, 0.0f, 0.0f});
            }
            return vectors;
        }

        @Override
        public double similarity(float[] a, float[] b) {
            return similarityValue;
        }
    }

    /** Stub for the concrete EssayVectorStore: returns fixed essays, records the query. */
    static class StubEssayVectorStore extends EssayVectorStore {
        int recordedTopK = -1;
        String recordedExamType;
        private final List<Map<String, Object>> essaysToReturn;

        StubEssayVectorStore(AiGateway gateway) {
            super(gateway, new ObjectMapper());
            Map<String, Object> doc = new LinkedHashMap<>();
            doc.put("id", "cet4-001");
            doc.put("title", "The Value of Reading");
            doc.put("topic", "Reading");
            doc.put("level", "四级");
            doc.put("content", SAMPLE_ESSAY_CONTENT);
            doc.put("score", 14.0);
            doc.put("similarity", 0.93);
            this.essaysToReturn = List.of(doc);
        }

        @Override
        public List<Map<String, Object>> findSimilar(String text, String examType, int topK) {
            recordedTopK = topK;
            recordedExamType = examType;
            return essaysToReturn;
        }
    }

    // ------------------------------------------------------------------
    // Drivers (bottom-up): stand in for the upper-layer callers
    // ------------------------------------------------------------------

    /** Drives the real EssayVectorStore without a Spring context. */
    static class VectorStoreDriver {
        static List<Map<String, Object>> findSimilar(EssayVectorStore store, String essay) {
            return store.findSimilar(essay, "CET4", 2);
        }
    }

    /** Stands in for WritingService and drives the real WritingScorer. */
    static class IntegrationDriver {
        private final WritingScorer scorer;

        IntegrationDriver(WritingScorer scorer) {
            this.scorer = scorer;
        }

        WritingGradeResponse grade(WritingGradeRequest request) {
            return scorer.score(request);
        }
    }

    // ------------------------------------------------------------------
    // Fixtures
    // ------------------------------------------------------------------

    private static String essayOf(int words) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append("word").append(i);
        }
        return sb.toString();
    }

    private static WritingGradeRequest cet4Request() {
        return new WritingGradeRequest("CET4", "The Importance of Reading", essayOf(130), null, null);
    }

    // ------------------------------------------------------------------
    // Case 1: top-down with stubs
    // ------------------------------------------------------------------

    @Test
    void topDownIntegrationWithStubs() {
        StubAiGateway gateway = new StubAiGateway();
        StubEssayVectorStore vectorStore = new StubEssayVectorStore(gateway);
        IntegrationDriver driver = new IntegrationDriver(
                new WritingScorer(gateway, vectorStore, new ObjectMapper()));

        WritingGradeResponse response = driver.grade(cet4Request());

        assertEquals(13.0, response.overall(), 0.0001);
        assertEquals("13-15档", response.band());
        assertEquals(8, response.dimensions().size());
        assertEquals(1, response.sentences().size());
        assertEquals(1, response.similarEssays().size());
        assertEquals(130, response.wordCount());
        assertEquals(92.3, response.total106(), 0.0001);
        assertEquals(86.7, response.totalScorePercent(), 0.0001);

        // Contract of the boundary between WritingScorer and AiGateway.
        assertEquals(2, gateway.chatJsonUserCalls);
        assertEquals(0.7, gateway.lastTemperature, 0.0001);
        assertEquals(2048, gateway.lastMaxTokens);
        assertEquals(2, gateway.prompts.size());
        for (String prompt : gateway.prompts) {
            assertFalse(prompt.contains("{level}"));
            assertFalse(prompt.contains("{topic}"));
            assertFalse(prompt.contains("{essay}"));
        }
        // Boundary between WritingScorer and EssayVectorStore.
        assertEquals(2, vectorStore.recordedTopK);
        assertEquals("CET4", vectorStore.recordedExamType);
    }

    // ------------------------------------------------------------------
    // Case 2: bottom-up with drivers and a real EssayVectorStore
    // ------------------------------------------------------------------

    @Test
    void bottomUpIntegrationWithDrivers(@TempDir Path tempDir) throws Exception {
        Path essaysDir = Files.createDirectories(tempDir.resolve("essays"));
        Path cacheDir = tempDir.resolve("vector_store");
        Files.writeString(essaysDir.resolve("cet4.json"), """
                [{"id":"cet4-001","title":"The Value of Reading","topic":"Reading",
                  "level":"四级","score":14.0,"content":"%s"}]
                """.formatted(SAMPLE_ESSAY_CONTENT));

        StubAiGateway gateway = new StubAiGateway();
        EssayVectorStore realStore = new EssayVectorStore(gateway, new ObjectMapper());
        ReflectionTestUtils.setField(realStore, "essaysDir", essaysDir.toString());
        ReflectionTestUtils.setField(realStore, "cacheDir", cacheDir.toString());

        // First assemble the lower layer on its own.
        List<Map<String, Object>> similar = VectorStoreDriver.findSimilar(realStore, essayOf(130));
        assertEquals(1, similar.size());
        assertEquals(0.93, ((Number) similar.get(0).get("similarity")).doubleValue(), 0.0001);
        assertEquals("cet4-001", similar.get(0).get("id"));
        try (var caches = Files.list(cacheDir)) {
            assertTrue(caches.anyMatch(p -> p.getFileName().toString().startsWith("fanwen_")
                    && p.getFileName().toString().endsWith(".json")), "vector cache should be written to disk");
        }

        // Then attach the real lower layer to the real upper layer.
        WritingGradeResponse response = new IntegrationDriver(
                new WritingScorer(gateway, realStore, new ObjectMapper())).grade(cet4Request());
        assertEquals(13.0, response.overall(), 0.0001);
        assertEquals(1, response.similarEssays().size());
        assertEquals("cet4-001", response.similarEssays().get(0).get("id"));
    }

    // ------------------------------------------------------------------
    // Case 3: lower-level failure degrades instead of crashing
    // ------------------------------------------------------------------

    @Test
    void lowerLevelFailureDegradesGracefully() {
        StubAiGateway gateway = new StubAiGateway();
        gateway.failGradingRound = true;
        StubEssayVectorStore vectorStore = new StubEssayVectorStore(gateway);

        WritingGradeResponse response = new IntegrationDriver(
                new WritingScorer(gateway, vectorStore, new ObjectMapper())).grade(cet4Request());

        assertTrue(response.feedback().contains("AI 评分解析失败"));
        assertEquals(0.0, response.overall(), 0.0001);
        // Local word-count check and essay retrieval survive the model failure.
        assertEquals(130, response.wordCount());
        assertEquals(1, response.similarEssays().size());
        // Known efficiency defect D-02: the chain does not short-circuit after a failed round.
        assertEquals(2, gateway.chatJsonUserCalls);
        assertEquals(1, response.sentences().size());
    }
}
