package com.amilingo.platform.common.dto.response;

import com.amilingo.platform.module.user.entity.user.UserStat;

/** Summary consumed by the account dashboard. */
public record UserStatsDTO(Long totalExp, Integer totalDays, Integer currentStreak, Integer level, Integer badgeCount) {
    public static UserStatsDTO from(UserStat stat) {
        long exp = stat.getTotalExp() == null ? 0L : stat.getTotalExp();
        return new UserStatsDTO(exp, stat.getTotalDays() == null ? 0 : stat.getTotalDays(),
                stat.getCurrentStreak() == null ? 0 : stat.getCurrentStreak(),
                Math.toIntExact(Math.min(Integer.MAX_VALUE, exp / 100 + 1)),
                stat.getBadges() == null ? 0 : stat.getBadges().size());
    }
}
