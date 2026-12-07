package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 竞赛区用户级滑动窗口限流，防止报名/取消接口被脚本高频刷。 */
@Component
public class ContestRateLimiter {

    private static final long WINDOW_MILLIS = 60_000L;
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final int maxPerMinute;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public ContestRateLimiter(@Value("${contest.rate-limit.per-minute:10}") int maxPerMinute) {
        this.maxPerMinute = Math.max(1, maxPerMinute);
    }

    /**
     * 记录一次请求；超过每分钟上限时抛出 429。
     *
     * @param userId 主站用户 ID
     * @param action 操作名（register / cancel 等），不同操作独立计数
     */
    public void check(Long userId, String action) {
        if (userId == null) {
            return;
        }
        evictIfCrowded();
        String key = action + ":" + userId;
        Deque<Long> window = hits.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() >= WINDOW_MILLIS) {
                window.pollFirst();
            }
            if (window.size() >= maxPerMinute) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                        "Too many attempts. Please wait a minute and try again.");
            }
            window.addLast(now);
        }
    }

    /** 长期运行后清理过期键，避免 Map 无限增长。 */
    private void evictIfCrowded() {
        if (hits.size() <= MAX_TRACKED_KEYS) {
            return;
        }
        long now = System.currentTimeMillis();
        hits.entrySet().removeIf(entry -> {
            Deque<Long> window = entry.getValue();
            synchronized (window) {
                return window.isEmpty() || now - window.peekLast() >= WINDOW_MILLIS;
            }
        });
    }
}