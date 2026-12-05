package com.amilingo.platform.module.user.entity.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 用户隐私设置：控制资料、统计、徽章、宠物与联系方式对他人可见性。
 * 每个用户一行，首次访问时按默认值创建。
 */
@Entity
@Builder
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "user_privacy_settings")
public class UserPrivacySetting {
    @Id
    @Column(name = "user_id", updatable = false, nullable = false, unique = true)
    private Long userId;

    /** 个人主页是否公开 */
    @Column(nullable = false)
    private boolean profilePublic;

    /** 是否对外展示等级 / 经验 / 连续打卡等统计 */
    @Column(nullable = false)
    private boolean showStats;

    /** 是否对外展示徽章墙 */
    @Column(nullable = false)
    private boolean showBadges;

    /** 是否对外展示宠物 */
    @Column(nullable = false)
    private boolean showPet;

    /** 是否允许他人通过邮箱搜索到自己 */
    @Column(nullable = false)
    private boolean searchableByEmail;

    /** 是否允许他人通过手机号搜索到自己 */
    @Column(nullable = false)
    private boolean searchableByPhone;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /** 默认设置：资料/统计/徽章/宠物公开，联系方式不可被搜索。 */
    public static UserPrivacySetting defaults(Long userId) {
        return UserPrivacySetting.builder()
                .userId(userId)
                .profilePublic(true)
                .showStats(true)
                .showBadges(true)
                .showPet(true)
                .searchableByEmail(false)
                .searchableByPhone(false)
                .build();
    }
}
