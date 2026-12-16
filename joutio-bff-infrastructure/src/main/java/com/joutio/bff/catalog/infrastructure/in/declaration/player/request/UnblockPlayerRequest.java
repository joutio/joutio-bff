package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.player.domain.command.PlayerBlockCommand.UnblockPlayerCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code unblock-player} : le joueur visé. */
public record UnblockPlayerRequest(@NotBlank String userId) {

    public UnblockPlayerCommand toCommand(SessionPlayer blocker) {
        return UnblockPlayerCommand.of(
                blocker.playerId(),
                new PlayerIdentifier(userId),
                Instant.now());
    }
}
