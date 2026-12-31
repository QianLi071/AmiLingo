package com.amilingo.platform.module.lang.ai;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.infra.ai.AiGateway;
import com.amilingo.platform.module.lang.dto.request.WritingGradeRequest;
import com.amilingo.platform.module.lang.dto.response.WritingGradeResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Degradation contracts of the AI grading chain (CH-02 in the traceability matrix).
 * Complements {@code WritingChainIntegrationTest}: that test fails only the grading round,
 * while this one covers both rounds failing, the suggestion round failing alone, and the
 * vector store swallowing an embedding outage.
 */
class WritingScorerDegradationTest {

    private static final String SUGGESTION_MARKER = "你是大学英语四六级写作辅导老师，对作文逐句批改";
    private static final String GRADE_JSON = """
            {"scores":{"content":13.0,"structure":13.0,"logic":13.0,"grammar":13.0,
             "vocabulary":13.0,"sentence_variety":13.0,"naturalness":13.0,"template_trace":13.0},
             "total_score":13.0,"band":"13-15档","overall_comment":"整体完成度较高"}
            """;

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

    private static final WritingGradeRequest REQUEST =
            new WritingGradeRequest("CET4", "The Importance of Reading", essayOf(130), null, null);

    @Test
    void bothModelRoundsDegradeButLocalChecksSurvive() {
        AiGateway ai = mock(AiGateway.class);
        EssayVectorStore store = mock(EssayVectorStore.class);
        when(ai.chatJsonUser(anyString(), anyDouble(), anyInt()))
                .thenThrow(new IllegalStateException("8081 Gemma unavailable"));
        when(store.findSimilar(anyString(), anyString(), anyInt()))
                .thenReturn(List.of(Map.of("id", "cet4-001")));

        WritingGradeResponse response =
                new WritingScorer(ai, store, new ObjectMapper()).score(REQUEST);

        assertTrue(response.feedback().contains("AI 评分解析失败"));
        assertTrue(response.summary().contains("AI 批改建议生成失败"));
        assertTrue(response.sentences().isEmpty());
        assertEquals(0.0, response.overall(), 0.0001);
        assertEquals("", response.band());
        // Local checks and essay retrieval are unaffected by the model outage.
        assertEquals(130, response.wordCount());
        assertEquals(1, response.similarEssays().size());
        assertEquals(8, response.dimensionLabels().size());
        assertNotNull(response.generatedAt());
        // D-02: no short-circuit, the second round and retrieval still run.
        verify(ai, times(2)).chatJsonUser(anyString(), eq(0.7), eq(2048));
        verify(store).findSimilar(anyString(), eq("CET4"), eq(2));
    }

    @Test
    void onlySuggestionRoundFailsLeavesGradeIntact() {
        AiGateway ai = mock(AiGateway.class);
        EssayVectorStore store = mock(EssayVectorStore.class);
        when(ai.chatJsonUser(anyString(), anyDouble(), anyInt())).thenAnswer(invocation -> {
            String prompt = invocation.getArgument(0);
            if (prompt.contains(SUGGESTION_MARKER)) {
                throw new IllegalStateException("8081 Gemma unavailable on suggestion round");
            }
            return GRADE_JSON;
        });
        when(store.findSimilar(anyString(), anyString(), anyInt())).thenReturn(List.of());

        WritingGradeResponse response =
                new WritingScorer(ai, store, new ObjectMapper()).score(REQUEST);

        assertEquals(13.0, response.overall(), 0.0001);
        assertEquals("13-15档", response.band());
        assertEquals(8, response.dimensions().size());
        assertTrue(response.sentences().isEmpty());
        assertTrue(response.summary().contains("AI 批改建议生成失败"));
        verify(ai, times(2)).chatJsonUser(anyString(), anyDouble(), anyInt());
    }

    @Test
    void vectorStoreSwallowsEmbeddingOutage(@TempDir Path tempDir) throws Exception {
        Path essaysDir = Files.createDirectories(tempDir.resolve("essays"));
        Path cacheDir = tempDir.resolve("vector_store");
        Files.writeString(essaysDir.resolve("cet4.json"), """
                [{"id":"cet4-001","title":"The Value of Reading","topic":"Reading",
                  "level":"四级","score":14.0,"content":"Reading broadens the mind."}]
                """);

        AiGateway ai = mock(AiGateway.class);
        AtomicInteger embedCalls = new AtomicInteger();
        when(ai.embed(anyList())).thenAnswer(invocation -> {
            if (embedCalls.getAndIncrement() == 0) {
                // First call builds the vector cache during lazy loading.
                return List.of(new float[]{1.0f, 0.0f, 0.0f});
            }
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "8082 unavailable");
        });

        EssayVectorStore store = new EssayVectorStore(ai, new ObjectMapper());
        ReflectionTestUtils.setField(store, "essaysDir", essaysDir.toString());
        ReflectionTestUtils.setField(store, "cacheDir", cacheDir.toString());

        assertTrue(store.findSimilar(essayOf(130), "CET4", 2).isEmpty());
        assertEquals(2, embedCalls.get());
        verify(ai, never()).similarity(any(), any());
    }
}
