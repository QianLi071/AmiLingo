package com.amilingo.platform.module.career.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.dto.response.BrowserPageInspectionView;
import com.amilingo.platform.module.career.service.BrowserPageInspectionService.FetchResult;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrowserPageInspectionServiceTest {

    private static final InetAddress PUBLIC = address(93, 184, 216, 34);

    @Test
    void reportsEmbeddablePageWithTitle() {
        var service = service(Map.of("https://jobs.example.com/a",
                page(200, Map.of("Content-Type", "text/html; charset=utf-8"), "<html><head><title> 校园招聘 &amp; 实习 </title>")));

        BrowserPageInspectionView view = service.inspect("https://jobs.example.com/a");

        assertTrue(view.reachable());
        assertTrue(view.embeddable());
        assertEquals("校园招聘 & 实习", view.title());
        assertNull(view.reason());
    }

    @Test
    void detectsFrameBlockingHeaders() {
        var service = service(Map.of(
                "https://a.example.com/", page(200, Map.of("X-Frame-Options", "SAMEORIGIN"), "<title>A</title>"),
                "https://b.example.com/", page(200, Map.of("Content-Security-Policy", "default-src 'self'; frame-ancestors 'self'"), ""),
                "https://c.example.com/", page(200, Map.of("Content-Security-Policy", "frame-ancestors *"), "")));

        BrowserPageInspectionView a = service.inspect("https://a.example.com/");
        assertFalse(a.embeddable());
        assertEquals("A", a.title(), "title is still read for the application tracker");
        assertNotNull(a.reason());
        assertFalse(service.inspect("https://b.example.com/").embeddable());
        assertTrue(service.inspect("https://c.example.com/").embeddable());
    }

    @Test
    void followsRedirectsAndRevalidatesEachHop() {
        List<String> fetched = new ArrayList<>();
        Map<String, FetchResult> pages = new HashMap<>();
        pages.put("https://short.example.com/x", page(302, Map.of("Location", "https://careers.example.com/list"), ""));
        pages.put("https://careers.example.com/list", page(200, Map.of(), "<title>Careers</title>"));
        pages.put("https://evil.example.com/", page(302, Map.of("Location", "https://intranet.example.com/admin"), ""));
        var service = new BrowserPageInspectionService(uri -> {
            fetched.add(uri.toString());
            return pages.get(uri.toString());
        }, host -> new InetAddress[]{host.startsWith("intranet") ? address(10, 0, 0, 5) : PUBLIC});

        BrowserPageInspectionView ok = service.inspect("https://short.example.com/x");
        assertEquals("https://careers.example.com/list", ok.finalUrl());
        assertEquals("Careers", ok.title());

        BrowserPageInspectionView blocked = service.inspect("https://evil.example.com/");
        assertFalse(blocked.reachable());
        assertFalse(fetched.contains("https://intranet.example.com/admin"), "private redirect target is never fetched");
    }

    @Test
    void rejectsNonHttpsAndInternalTargets() {
        var service = service(Map.of());
        assertThrows(ApiException.class, () -> service.inspect("http://example.com/"));
        assertThrows(ApiException.class, () -> service.inspect("file:///etc/passwd"));
        assertThrows(ApiException.class, () -> service.inspect(" "));

        assertFalse(service.inspect("https://localhost/").reachable());
        assertFalse(service.inspect("https://example.com:8443/").reachable());
        assertFalse(service.inspect("https://user:pw@example.com/").reachable());
    }

    @Test
    void classifiesPrivateAddresses() throws UnknownHostException {
        assertTrue(BrowserPageInspectionService.isPrivate(address(127, 0, 0, 1)));
        assertTrue(BrowserPageInspectionService.isPrivate(address(10, 1, 2, 3)));
        assertTrue(BrowserPageInspectionService.isPrivate(address(172, 16, 0, 1)));
        assertTrue(BrowserPageInspectionService.isPrivate(address(192, 168, 1, 1)));
        assertTrue(BrowserPageInspectionService.isPrivate(address(169, 254, 169, 254)));
        assertTrue(BrowserPageInspectionService.isPrivate(address(100, 64, 0, 1)));
        assertTrue(BrowserPageInspectionService.isPrivate(InetAddress.getByName("::1")));
        assertTrue(BrowserPageInspectionService.isPrivate(InetAddress.getByName("fd00::1")));
        assertFalse(BrowserPageInspectionService.isPrivate(PUBLIC));
    }

    @Test
    void networkFailureIsReportedNotThrown() {
        var service = new BrowserPageInspectionService(uri -> {
            throw new java.io.IOException("timeout");
        }, host -> new InetAddress[]{PUBLIC});
        BrowserPageInspectionView view = service.inspect("https://slow.example.com/");
        assertFalse(view.reachable());
        assertFalse(view.embeddable());
        assertNotNull(view.reason());
    }

    private static BrowserPageInspectionService service(Map<String, FetchResult> pages) {
        return new BrowserPageInspectionService(uri -> {
            FetchResult result = pages.get(uri.toString());
            if (result == null) {
                throw new java.io.IOException("not found in fake network: " + uri);
            }
            return result;
        }, host -> new InetAddress[]{PUBLIC});
    }

    private static FetchResult page(int status, Map<String, String> headers, String body) {
        Map<String, List<String>> map = new HashMap<>();
        headers.forEach((k, v) -> map.put(k, List.of(v)));
        return new FetchResult(status, map, body.getBytes(StandardCharsets.UTF_8));
    }

    private static InetAddress address(int a, int b, int c, int d) {
        try {
            return InetAddress.getByAddress(new byte[]{(byte) a, (byte) b, (byte) c, (byte) d});
        } catch (UnknownHostException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
