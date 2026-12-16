package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.player.domain.command.PlayerBlockCommand.BlockPlayerCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code block-player} : le joueur visé. */
public record BlockPlayerRequest(@NotBlank String userId) {

    public BlockPlayerCommand toCommand(String blockerId) {
        return BlockPlayerCommand.of(
                new PlayerIdentifier(blockerId),
                new PlayerIdentifier(userId),
                Instant.now());
    }
}
