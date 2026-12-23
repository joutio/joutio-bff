package com.joutio.bff.action.profile;

import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerBioCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.PlayerBio;
import jakarta.validation.constraints.NotBlank;

/** Corps de {@code PUT /api/me/profile/bio} ; l'effacer est {@code DELETE}. */
public record UpdatePlayerBioRequest(@NotBlank String bio) {

    public UpdatePlayerBioCommand toCommand(PlayerIdentifier playerId) {
        return UpdatePlayerBioCommand.of(playerId, playerId, new PlayerBio(bio));
    }
}
