package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 用户级滑动窗口限流的单元测试。 */
class ContestRateLimiterTest {

    @Test
    void rejectsRequestsAboveThePerMinuteLimit() {
        ContestRateLimiter limiter = new ContestRateLimiter(2);

        assertDoesNotThrow(() -> limiter.check(1L, "register"));
        assertDoesNotThrow(() -> limiter.check(1L, "register"));

        ApiException exception = assertThrows(ApiException.class,
                () -> limiter.check(1L, "register"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, exception.getStatus());
    }

    @Test
    void countsActionsIndependently() {
        ContestRateLimiter limiter = new ContestRateLimiter(1);

        limiter.check(1L, "register");

        assertDoesNotThrow(() -> limiter.check(1L, "cancel"));
    }
}