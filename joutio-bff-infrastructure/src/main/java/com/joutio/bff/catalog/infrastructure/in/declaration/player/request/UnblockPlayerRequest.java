package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.player.domain.command.PlayerBlockCommand.UnblockPlayerCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code unblock-player} : le joueur visé. */
public record UnblockPlayerRequest(@NotBlank String userId) {

    public UnblockPlayerCommand toCommand(String blockerId) {
        return UnblockPlayerCommand.of(
                new PlayerIdentifier(blockerId),
                new PlayerIdentifier(userId),
                Instant.now());
    }
}
