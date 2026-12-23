package com.joutio.bff.admin.user;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.player.domain.model.BannerUrl;
import com.joutio.player.domain.model.CountryCode;
import com.joutio.player.domain.model.PlayerBio;
import com.joutio.player.domain.query.PlayerProfile;
import org.jspecify.annotations.Nullable;

/** Le profil public du joueur, tel que la console le contrôle. */
public record AdminProfileItem(PlayerCard player,
                               @Nullable PlayerBio bio,
                               @Nullable CountryCode country,
                               @Nullable BannerUrl bannerUrl) {

    public static AdminProfileItem of(PlayerProfile profile) {
        return new AdminProfileItem(PlayerCard.of(profile), profile.bio(), profile.country(), profile.bannerUrl());
    }
}
