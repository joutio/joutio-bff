package com.joutio.bff.catalog.infrastructure.in.declaration.game.request;

import com.joutio.game.domain.command.GameCommand;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotBlank;

/** Corps de {@code abandon-game}. */
public record ForfeitGameRequest(@NotBlank String gameId) {

    /** Abandon : la partie est perdue par forfait. */
    public GameCommand.ForfeitGameCommand toCommand(String userId) {
        return new GameCommand.ForfeitGameCommand(
                new GameIdentifier(gameId),
                new PlayerIdentifier(userId));
    }
}
