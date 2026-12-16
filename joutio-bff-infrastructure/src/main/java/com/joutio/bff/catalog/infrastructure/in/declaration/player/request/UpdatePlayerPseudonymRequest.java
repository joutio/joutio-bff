package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerPseudonymCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.Pseudonym;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code update-pseudonym}. */
public record UpdatePlayerPseudonymRequest(@NotBlank String pseudonym) {

    public UpdatePlayerPseudonymCommand toCommand(SessionPlayer player) {
        PlayerIdentifier playerId = player.playerId();
        return UpdatePlayerPseudonymCommand.of(playerId, playerId, new Pseudonym(pseudonym), Instant.now());
    }
}
