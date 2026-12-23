package com.joutio.bff.action.profile;

import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerPseudonymCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.Pseudonym;
import jakarta.validation.constraints.NotNull;

/** Corps de {@code PUT /api/me/profile/pseudonym} : player en juge la forme et l'unicité. */
public record UpdatePlayerPseudonymRequest(@NotNull String pseudonym) {

    public UpdatePlayerPseudonymCommand toCommand(PlayerIdentifier playerId) {
        return UpdatePlayerPseudonymCommand.of(playerId, playerId, new Pseudonym(pseudonym));
    }
}
