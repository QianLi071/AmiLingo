package com.amilingo.platform.module.user.service;

import com.amilingo.platform.common.dto.response.UserStatsDTO;
import com.amilingo.platform.module.user.entity.user.UserStat;
import com.amilingo.platform.module.user.repository.UserStatRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;

/**
 * 用户成长统计（经验 / 连续打卡 / 徽章）读取链路。
 */
@Service
public class UserStatsService {

    private final UserStatRepository userStatRepository;

    public UserStatsService(UserStatRepository userStatRepository) {
        this.userStatRepository = userStatRepository;
    }

    /**
     * 读取当前用户统计，不存在则按零值创建（老用户无统计行的兜底）。
     * 事务内完成 DTO 转换，避免 badges 懒加载脱离会话。
     */
    @Transactional
    public UserStatsDTO getStats(Long userId) {
        UserStat stat = userStatRepository.findById(userId).orElseGet(() -> createDefault(userId));
        return UserStatsDTO.from(stat);
    }

    private UserStat createDefault(Long userId) {
        try {
            return userStatRepository.save(UserStat.builder()
                    .user(userId)
                    .totalExp(0L)
                    .totalDays(0)
                    .currentStreak(0)
                    .badges(new ArrayList<>())
                    .build());
        } catch (DataIntegrityViolationException e) {
            // 并发首建冲突：回查获胜方
            return userStatRepository.findById(userId).orElseThrow(() -> e);
        }
    }
}
