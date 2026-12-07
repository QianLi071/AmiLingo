package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.entity.ContestAiUsage;
import com.amilingo.platform.module.contest.repository.ContestAiUsageRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** AI 每日额度与 token 用量的持久化服务。 */
@Service
public class ContestAiUsageService {

    private final ContestAiUsageRepository usageRepository;

    public ContestAiUsageService(ContestAiUsageRepository usageRepository) {
        this.usageRepository = usageRepository;
    }

    /**
     * 检查并消耗一次生成额度；独立事务，避免被外层只读事务限制。
     * 超限时抛出 429。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void consumeQuota(Long userId, int dailyLimit) {
        if (userId == null) {
            return;
        }
        LocalDate today = LocalDate.now();
        ContestAiUsage usage = usageRepository.findByUserIdAndUsageDate(userId, today)
                .orElseGet(() -> ContestAiUsage.builder()
                        .userId(userId)
                        .usageDate(today)
                        .build());
        if (usage.getRequestCount() >= dailyLimit) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Daily AI limit reached (" + dailyLimit + "). Please try again tomorrow.");
        }
        usage.setRequestCount(usage.getRequestCount() + 1);
        usageRepository.save(usage);
    }

    /** 记录一次 AI 调用的 token 用量，用于成本观察。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordTokens(Long userId, long promptTokens, long completionTokens, long totalTokens) {
        if (userId == null || (promptTokens == 0 && completionTokens == 0 && totalTokens == 0)) {
            return;
        }
        LocalDate today = LocalDate.now();
        ContestAiUsage usage = usageRepository.findByUserIdAndUsageDate(userId, today)
                .orElseGet(() -> ContestAiUsage.builder()
                        .userId(userId)
                        .usageDate(today)
                        .build());
        usage.setPromptTokens(usage.getPromptTokens() + promptTokens);
        usage.setCompletionTokens(usage.getCompletionTokens() + completionTokens);
        usage.setTotalTokens(usage.getTotalTokens() + totalTokens);
        usageRepository.save(usage);
    }
}