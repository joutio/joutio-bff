package com.joutio.bff.screen.profile;

import com.joutio.player.domain.model.PlayerAvatar;
import com.joutio.player.domain.query.PlayerProfile;
import org.jspecify.annotations.Nullable;

/**
 * Éditer mon profil : les champs tels qu'ils sont, que le formulaire part de ; l'avatar s'édite sur son écran.
 *
 * @param avatar l'avatar porté, {@code null} : les initiales
 */
public record ProfileEditScreen(String pseudonym,
                                @Nullable String bio,
                                @Nullable String country,
                                @Nullable String bannerUrl,
                                @Nullable PlayerAvatar avatar) {

    public static ProfileEditScreen of(PlayerProfile profile) {
        return new ProfileEditScreen(
                profile.pseudonym().value(),
                profile.bio() == null ? null : profile.bio().value(),
                profile.country() == null ? null : profile.country().value(),
                profile.bannerUrl() == null ? null : profile.bannerUrl().value(),
                profile.avatar());
    }
}
