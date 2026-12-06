package com.amilingo.platform.module.user.repository;

import com.amilingo.platform.module.user.entity.user.UserPrivacySetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserPrivacySettingRepository extends JpaRepository<UserPrivacySetting, Long> {
}
