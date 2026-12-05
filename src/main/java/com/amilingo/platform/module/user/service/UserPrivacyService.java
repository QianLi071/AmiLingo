package com.amilingo.platform.module.user.service;

import com.amilingo.platform.common.dto.request.PrivacySettingsDTO;
import com.amilingo.platform.module.user.entity.user.UserPrivacySetting;
import com.amilingo.platform.module.user.repository.UserPrivacySettingRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户隐私设置读取与更新链路。
 */
@Service
public class UserPrivacyService {

    private final UserPrivacySettingRepository repository;

    public UserPrivacyService(UserPrivacySettingRepository repository) {
        this.repository = repository;
    }

    /** 读取隐私设置，不存在则按默认值创建。 */
    @Transactional
    public PrivacySettingsDTO getSettings(Long userId) {
        return PrivacySettingsDTO.from(getOrCreate(userId));
    }

    /** 更新隐私设置（PATCH 语义：仅覆盖提交的字段）。 */
    @Transactional
    public PrivacySettingsDTO updateSettings(Long userId, PrivacySettingsDTO request) {
        UserPrivacySetting entity = getOrCreate(userId);
        if (request != null) {
            request.applyTo(entity);
        }
        return PrivacySettingsDTO.from(repository.save(entity));
    }

    private UserPrivacySetting getOrCreate(Long userId) {
        return repository.findById(userId).orElseGet(() -> createDefault(userId));
    }

    private UserPrivacySetting createDefault(Long userId) {
        try {
            return repository.save(UserPrivacySetting.defaults(userId));
        } catch (DataIntegrityViolationException e) {
            // 并发首建冲突：回查获胜方
            return repository.findById(userId).orElseThrow(() -> e);
        }
    }
}
