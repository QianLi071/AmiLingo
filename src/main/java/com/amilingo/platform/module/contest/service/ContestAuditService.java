package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.module.contest.entity.ContestAuditLog;
import com.amilingo.platform.module.contest.repository.ContestAuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 记录竞赛区敏感操作，审计写入失败不影响主流程。 */
@Service
public class ContestAuditService {

    private static final Logger log = LoggerFactory.getLogger(ContestAuditService.class);

    private final ContestAuditLogRepository auditLogRepository;

    public ContestAuditService(ContestAuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long actorId, Long contestId, String action, String detail) {
        if (actorId == null) {
            return;
        }
        try {
            auditLogRepository.save(ContestAuditLog.builder()
                    .contestId(contestId)
                    .actorId(actorId)
                    .action(trim(action, 32))
                    .detail(trim(detail, 500))
                    .build());
        } catch (RuntimeException exception) {
            // 审计是辅助能力，不能因为写入失败而中断老师的管理操作。
            log.warn("Failed to write contest audit log: {}", exception.getMessage());
        }
    }

    private String trim(String value, int max) {
        if (value == null) {
            return null;
        }
        String cleaned = value.trim();
        return cleaned.length() <= max ? cleaned : cleaned.substring(0, max);
    }

    @Transactional(readOnly = true)
    public List<ContestAuditLog> list(Long contestId) {
        return auditLogRepository.findTop100ByContestIdOrderByCreatedAtDesc(contestId);
    }
}