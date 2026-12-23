package com.joutio.bff.action.profile;

import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerBannerCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.BannerUrl;
import jakarta.validation.constraints.NotBlank;

/** Corps de {@code PUT /api/me/profile/banner} : l'URL rendue par {@code POST /api/media} ; l'effacer est {@code DELETE}. */
public record UpdatePlayerBannerRequest(@NotBlank String bannerUrl) {

    public UpdatePlayerBannerCommand toCommand(PlayerIdentifier playerId) {
        return UpdatePlayerBannerCommand.of(playerId, playerId, new BannerUrl(bannerUrl));
    }
}
