package com.amilingo.platform.common.dto.request;

import com.amilingo.platform.module.user.entity.user.UserPrivacySetting;

/** Nullable fields provide PATCH-style updates. */
public record PrivacySettingsDTO(Boolean profilePublic, Boolean showStats, Boolean showBadges,
                                 Boolean showPet, Boolean searchableByEmail, Boolean searchableByPhone) {
    public static PrivacySettingsDTO from(UserPrivacySetting value) {
        return new PrivacySettingsDTO(value.isProfilePublic(), value.isShowStats(), value.isShowBadges(),
                value.isShowPet(), value.isSearchableByEmail(), value.isSearchableByPhone());
    }
    public void applyTo(UserPrivacySetting value) {
        if (profilePublic != null) value.setProfilePublic(profilePublic);
        if (showStats != null) value.setShowStats(showStats);
        if (showBadges != null) value.setShowBadges(showBadges);
        if (showPet != null) value.setShowPet(showPet);
        if (searchableByEmail != null) value.setSearchableByEmail(searchableByEmail);
        if (searchableByPhone != null) value.setSearchableByPhone(searchableByPhone);
    }
}
