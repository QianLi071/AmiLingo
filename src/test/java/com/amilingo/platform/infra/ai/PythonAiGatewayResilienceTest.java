package com.amilingo.platform.infra.ai;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.lang.dto.response.WritingGradeView;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * HTTP-boundary behaviour of {@link PythonAiGateway}: connection failures, non-2xx
 * responses, JSON-extraction fallbacks and the {@code total_score} field contract
 * (defect D-06 was a false positive for exactly this contract).
 *
 * <p>A local {@link HttpServer} on an ephemeral port stands in for llama-server, so the
 * tests need no model, no FastAPI service and no network access outside localhost.</p>
 */
class PythonAiGatewayResilienceTest {

    private HttpServer server;
    private PythonAiGateway gateway;
    private String baseUrl;

    @BeforeEach
    void setup() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();

        gateway = new PythonAiGateway(new ObjectMapper());
        ReflectionTestUtils.setField(gateway, "llmBaseUrl", baseUrl);
        ReflectionTestUtils.setField(gateway, "embeddingBaseUrl", baseUrl);
        ReflectionTestUtils.setField(gateway, "readTimeoutMs", 5000L);
    }

    @AfterEach
    void teardown() {
        server.stop(0);
    }

    private void respond(String path, int status, String body) {
        server.createContext(path, exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
    }

    private static String chatResponse(String content) {
        return new ObjectMapper().writeValueAsString(
                Map.of("choices", List.of(Map.of("message", Map.of("content", content)))));
    }

    @Test
    void connectionFailureGivesActionableError() {
        ReflectionTestUtils.setField(gateway, "llmBaseUrl", "http://127.0.0.1:1");

        ApiException ex = assertThrows(ApiException.class, () -> gateway.chat("system", "hello"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        assertTrue(ex.getMessage().contains("请先启动 llama-server"));
    }

    @Test
    void non2xxResponseIsServiceUnavailable() {
        respond("/v1/chat/completions", 500, "{\"error\":\"model overloaded\"}");

        ApiException ex = assertThrows(ApiException.class, () -> gateway.chat("system", "hello"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        assertTrue(ex.getMessage().contains("500"));
        assertTrue(ex.getMessage().contains("对话模型(8081)"));
    }

    @Test
    void chatJsonExtractsJsonFromChatterAndKeepsTotalScoreContract() {
        String content = "评分结果如下：{\"total_score\": 7.5, \"band\": \"Good\", "
                + "\"dimension_comments\": {\"TR\": \"切题充分\"}} 以上仅供参考";
        respond("/v1/chat/completions", 200, chatResponse(content));

        WritingGradeView view = gateway.chatJson("system", "grade this", WritingGradeView.class);

        assertEquals(7.5, view.totalScore(), 0.0001);
        assertEquals("Good", view.band());
        assertEquals("切题充分", view.dimensionComments().get("TR"));
    }

    @Test
    void chatJsonRejectsUnparseableModelOutput() {
        respond("/v1/chat/completions", 200, chatResponse("模型暂时无法给出评分，请稍后再试"));

        ApiException ex = assertThrows(ApiException.class,
                () -> gateway.chatJson("system", "grade this", WritingGradeView.class));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        assertTrue(ex.getMessage().contains("无法解析为 JSON"));
    }

    @Test
    void chatJsonUserSendsSingleUserMessageWithScoringParameters() throws Exception {
        AtomicReference<String> captured = new AtomicReference<>();
        server.createContext("/v1/chat/completions", exchange -> {
            captured.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = chatResponse("{\"total_score\": 6.0}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });

        String raw = gateway.chatJsonUser("the full grading prompt", 0.7, 2048);

        assertEquals("{\"total_score\": 6.0}", raw);
        JsonNode body = new ObjectMapper().readTree(captured.get());
        assertEquals(1, body.path("messages").size());
        assertEquals("user", body.path("messages").path(0).path("role").asText());
        assertEquals(0.7, body.path("temperature").asDouble(), 0.0001);
        assertEquals(2048, body.path("max_tokens").asInt());
        assertEquals("json_object", body.path("response_format").path("type").asText());
    }

    @Test
    void embedRejectsMalformedVectorResponse() {
        respond("/v1/embeddings", 200, "{\"data\":[]}");

        ApiException ex = assertThrows(ApiException.class, () -> gateway.embed(List.of("an essay")));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        assertTrue(ex.getMessage().contains("本地向量服务返回解析失败"));
    }
}
