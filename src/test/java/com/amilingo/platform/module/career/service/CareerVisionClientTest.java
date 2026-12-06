package com.amilingo.platform.module.career.service;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CareerVisionClientTest {

    @Test
    void readDocumentUploadsReferencesAndDeletesTemporaryFile() throws Exception {
        List<Request> requests = new ArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/files", exchange -> respond(exchange, requests, "{\"id\":\"file-123\"}"));
        server.createContext("/chat/completions", exchange -> respond(exchange, requests,
                "{\"choices\":[{\"message\":{\"content\":\"{\\\"company\\\":\\\"Example\\\"}\"}}]}"));
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            CareerVisionClient client = new CareerVisionClient(new ObjectMapper(), baseUrl, "test-key", "vision-test");

            assertEquals("{\"company\":\"Example\"}", client.readDocument("System", "Read it", "offer.pdf", "PDFDATA".getBytes(StandardCharsets.UTF_8)));

            assertEquals(3, requests.size());
            Request upload = requests.get(0);
            assertEquals("POST", upload.method());
            assertEquals("/files", upload.path());
            assertTrue(upload.contentType().startsWith("multipart/form-data; boundary="));
            assertTrue(upload.body().contains("name=\"purpose\""));
            assertTrue(upload.body().contains("text_recognition"));
            assertTrue(upload.body().contains("filename=\"offer.pdf\""));
            assertTrue(upload.body().contains("PDFDATA"));

            Request chat = requests.get(1);
            assertEquals("/chat/completions", chat.path());
            assertTrue(chat.body().contains("file-123"));
            assertTrue(chat.body().contains("vision-test"));
            assertEquals("DELETE", requests.get(2).method());
            assertEquals("/files/file-123", requests.get(2).path());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void readDocumentTextUsesStatelessOcrAndCombinesPages() throws Exception {
        List<Request> requests = new ArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/v1/tools/ocr", exchange -> respond(exchange, requests,
                "{\"pages\":[{\"index\":0,\"text\":\"Company: Example\"},{\"index\":1,\"text\":\"Salary: HKD 30000\"}]}"));
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            CareerVisionClient client = new CareerVisionClient(new ObjectMapper(), baseUrl, "test-key", "vision-test");

            assertEquals("Company: Example\n\nSalary: HKD 30000",
                    client.readDocumentText("offer.pdf", "PDFDATA".getBytes(StandardCharsets.UTF_8)));

            assertEquals(1, requests.size());
            Request ocr = requests.get(0);
            assertEquals("POST", ocr.method());
            assertEquals("/v1/tools/ocr", ocr.path());
            assertTrue(ocr.contentType().startsWith("multipart/form-data; boundary="));
            assertTrue(ocr.body().contains("name=\"purpose\""));
            assertTrue(ocr.body().contains("text_recognition"));
            assertTrue(ocr.body().contains("filename=\"offer.pdf\""));
            assertTrue(ocr.body().contains("PDFDATA"));
        } finally {
            server.stop(0);
        }
    }

    private static void respond(HttpExchange exchange, List<Request> requests, String response) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        requests.add(new Request(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                exchange.getRequestHeaders().getFirst("Content-Type"), body));
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private record Request(String method, String path, String contentType, String body) {}
}
