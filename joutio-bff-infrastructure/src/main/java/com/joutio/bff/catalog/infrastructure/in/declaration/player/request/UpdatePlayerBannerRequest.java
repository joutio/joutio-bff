package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerBannerCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.BannerUrl;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code update-banner} : {@code bannerUrl} absente efface la bannière. */
public record UpdatePlayerBannerRequest(@Nullable String bannerUrl) {

    public UpdatePlayerBannerCommand toCommand(SessionPlayer player) {
        PlayerIdentifier playerId = player.playerId();
        return UpdatePlayerBannerCommand.of(
                playerId,
                playerId,
                OptionalTextRules.of(bannerUrl, BannerUrl::new),
                Instant.now());
    }
}
