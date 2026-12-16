package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerBioCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.PlayerBio;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code update-bio} : {@code bio} absente ou vide efface la bio. */
public record UpdatePlayerBioRequest(@Nullable String bio) {

    public UpdatePlayerBioCommand toCommand(String userId) {
        PlayerIdentifier playerId = new PlayerIdentifier(userId);
        return UpdatePlayerBioCommand.of(
                playerId,
                playerId,
                OptionalTextRules.of(bio, PlayerBio::new),
                Instant.now());
    }
}
