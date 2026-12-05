package com.amilingo.platform.module.career.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.dto.response.BrowserPageInspectionView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 为内置浏览器检查网页：是否允许被 iframe 嵌入、网页标题是什么。
 * 只读取响应头和页面开头部分，不转发网页内容。
 *
 * <p>因为是后端代用户访问网址，必须防止被用来访问内网（SSRF）：
 * 只允许 https 和 443 端口；每一跳重定向都重新校验；拒绝回环、内网、链路本地、组播等地址。</p>
 */
@Service
public class BrowserPageInspectionService {

    private static final int MAX_REDIRECTS = 3;
    private static final int MAX_BODY_BYTES = 256 * 1024;
    private static final Duration TIMEOUT = Duration.ofSeconds(6);
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);
    private static final int CACHE_LIMIT = 500;
    private static final Pattern TITLE = Pattern.compile("<title[^>]*>(.*?)</title>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern META_CHARSET = Pattern.compile("<meta[^>]+charset=[\"']?([A-Za-z0-9_-]+)",
            Pattern.CASE_INSENSITIVE);

    /** 便于测试替换的网络访问。 */
    interface Fetcher {
        FetchResult fetch(URI uri) throws IOException, InterruptedException;
    }

    /** 便于测试替换的 DNS 解析。 */
    interface Resolver {
        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    record FetchResult(int status, Map<String, List<String>> headers, byte[] bodyPrefix) {
        Optional<String> header(String name) {
            return headers.entrySet().stream()
                    .filter(e -> e.getKey() != null && e.getKey().equalsIgnoreCase(name))
                    .flatMap(e -> e.getValue().stream())
                    .findFirst();
        }

        List<String> allHeaders(String name) {
            return headers.entrySet().stream()
                    .filter(e -> e.getKey() != null && e.getKey().equalsIgnoreCase(name))
                    .flatMap(e -> e.getValue().stream())
                    .toList();
        }
    }

    private record CacheEntry(BrowserPageInspectionView view, long expiresAt) {
    }

    private final Fetcher fetcher;
    private final Resolver resolver;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    @Autowired
    public BrowserPageInspectionService() {
        this(defaultFetcher(), InetAddress::getAllByName);
    }

    BrowserPageInspectionService(Fetcher fetcher, Resolver resolver) {
        this.fetcher = fetcher;
        this.resolver = resolver;
    }

    public BrowserPageInspectionView inspect(String rawUrl) {
        URI requested = parse(rawUrl);
        String key = requested.toString();
        CacheEntry cached = cache.get(key);
        if (cached != null && cached.expiresAt() > System.currentTimeMillis()) {
            return cached.view();
        }
        BrowserPageInspectionView view = doInspect(requested);
        if (cache.size() >= CACHE_LIMIT) {
            cache.clear();
        }
        cache.put(key, new CacheEntry(view, System.currentTimeMillis() + CACHE_TTL.toMillis()));
        return view;
    }

    private BrowserPageInspectionView doInspect(URI requested) {
        URI current = requested;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            String blocked = checkTarget(current);
            if (blocked != null) {
                return new BrowserPageInspectionView(requested.toString(), current.toString(), false, false, null, blocked);
            }
            FetchResult result;
            try {
                result = fetcher.fetch(current);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return unreachable(requested, current, "The check was interrupted. Please try again.");
            } catch (IOException | RuntimeException exception) {
                return unreachable(requested, current, "This site could not be reached. Use \"Open in new tab\" to visit it directly.");
            }
            if (result.status() >= 300 && result.status() < 400) {
                Optional<String> location = result.header("Location");
                if (location.isEmpty()) {
                    return unreachable(requested, current, "The site returned an invalid redirect.");
                }
                try {
                    current = current.resolve(location.get().trim());
                } catch (IllegalArgumentException exception) {
                    return unreachable(requested, current, "The site returned an invalid redirect.");
                }
                continue;
            }
            String title = extractTitle(result);
            String frameBlock = frameBlockReason(result);
            boolean reachable = result.status() < 400;
            String reason = frameBlock != null ? frameBlock
                    : reachable ? null : "The site returned an error (HTTP " + result.status() + "). Try opening it in a new tab.";
            return new BrowserPageInspectionView(requested.toString(), current.toString(),
                    reachable, frameBlock == null, title, reason);
        }
        return unreachable(requested, current, "Too many redirects. Please open it in a new tab.");
    }

    private BrowserPageInspectionView unreachable(URI requested, URI current, String reason) {
        return new BrowserPageInspectionView(requested.toString(), current.toString(), false, false, null, reason);
    }

    // ---------------------------------------------------------------- validation

    static URI parse(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank() || rawUrl.length() > 2000) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please enter a valid URL.");
        }
        URI uri;
        try {
            uri = new URI(rawUrl.trim()).normalize();
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The URL format is invalid.");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only URLs starting with https:// are supported.");
        }
        return uri;
    }

    /** 返回拒绝原因；允许访问时返回 null。 */
    String checkTarget(URI uri) {
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            return "Only https sites are supported.";
        }
        if (uri.getRawUserInfo() != null) {
            return "URLs with embedded credentials are not allowed.";
        }
        if (uri.getPort() != -1 && uri.getPort() != 443) {
            return "Only the standard https port is supported.";
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.equals("localhost") || host.endsWith(".localhost") || host.endsWith(".local")
                || host.endsWith(".internal") || !host.contains(".")) {
            return "Local and private network addresses are not allowed.";
        }
        InetAddress[] addresses;
        try {
            addresses = resolver.resolve(host);
        } catch (UnknownHostException exception) {
            return "This site could not be found. Please check the URL.";
        }
        for (InetAddress address : addresses) {
            if (isPrivate(address)) {
                return "Local and private network addresses are not allowed.";
            }
        }
        return null;
    }

    static boolean isPrivate(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return true;
        }
        byte[] b = address.getAddress();
        if (address instanceof Inet4Address) {
            int first = b[0] & 0xff;
            int second = b[1] & 0xff;
            return first == 0
                    || (first == 100 && second >= 64 && second <= 127)   // 100.64.0.0/10 运营商级 NAT
                    || (first == 192 && second == 0 && (b[2] & 0xff) == 0)
                    || (first == 198 && (second == 18 || second == 19))  // 基准测试网段
                    || first >= 240;
        }
        if (address instanceof Inet6Address) {
            int first = b[0] & 0xff;
            if ((first & 0xfe) == 0xfc) {
                return true;                                             // fc00::/7 唯一本地地址
            }
            boolean v4Mapped = true;
            for (int i = 0; i < 10; i++) {
                v4Mapped &= b[i] == 0;
            }
            if (v4Mapped && (b[10] & 0xff) == 0xff && (b[11] & 0xff) == 0xff) {
                try {
                    return isPrivate(InetAddress.getByAddress(new byte[]{b[12], b[13], b[14], b[15]}));
                } catch (UnknownHostException exception) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- analysis

    static String frameBlockReason(FetchResult result) {
        for (String value : result.allHeaders("X-Frame-Options")) {
            String option = value.trim().toUpperCase(Locale.ROOT);
            if (option.startsWith("DENY") || option.startsWith("SAMEORIGIN") || option.startsWith("ALLOW-FROM")) {
                return "This site does not allow being displayed inside other pages. Use \"Open in new tab\".";
            }
        }
        for (String policy : result.allHeaders("Content-Security-Policy")) {
            for (String directive : policy.split(";")) {
                String d = directive.trim().toLowerCase(Locale.ROOT);
                if (d.startsWith("frame-ancestors")) {
                    List<String> sources = List.of(d.substring("frame-ancestors".length()).trim().split("\\s+"));
                    if (!sources.contains("*")) {
                        return "This site does not allow being displayed inside other pages. Use \"Open in new tab\".";
                    }
                }
            }
        }
        return null;
    }

    static String extractTitle(FetchResult result) {
        byte[] body = result.bodyPrefix();
        if (body == null || body.length == 0) {
            return null;
        }
        Charset charset = charsetOf(result);
        Matcher matcher = TITLE.matcher(new String(body, charset));
        if (!matcher.find()) {
            return null;
        }
        String title = unescape(matcher.group(1)).replaceAll("\\s+", " ").trim();
        if (title.isEmpty()) {
            return null;
        }
        return title.length() > 200 ? title.substring(0, 200) : title;
    }

    private static Charset charsetOf(FetchResult result) {
        String contentType = result.header("Content-Type").orElse("");
        Matcher header = Pattern.compile("charset=([A-Za-z0-9_-]+)", Pattern.CASE_INSENSITIVE).matcher(contentType);
        String name = header.find() ? header.group(1) : null;
        if (name == null) {
            Matcher meta = META_CHARSET.matcher(new String(result.bodyPrefix(), StandardCharsets.ISO_8859_1));
            name = meta.find() ? meta.group(1) : null;
        }
        try {
            return name == null ? StandardCharsets.UTF_8 : Charset.forName(name);
        } catch (Exception exception) {
            return StandardCharsets.UTF_8;
        }
    }

    private static String unescape(String value) {
        return value.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ");
    }

    // ---------------------------------------------------------------- network

    private static Fetcher defaultFetcher() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        return uri -> {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(TIMEOUT)
                    .header("User-Agent", "Mozilla/5.0 (compatible; AmiLingoCareerBrowser/1.0)")
                    .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.5")
                    .GET()
                    .build();
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                byte[] prefix = response.statusCode() >= 300 && response.statusCode() < 400
                        ? new byte[0]
                        : body.readNBytes(MAX_BODY_BYTES);
                return new FetchResult(response.statusCode(), response.headers().map(), prefix);
            }
        };
    }
}
