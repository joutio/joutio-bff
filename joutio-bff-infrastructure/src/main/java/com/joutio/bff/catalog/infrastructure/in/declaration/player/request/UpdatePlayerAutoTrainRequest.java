package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.player.domain.command.PlayerSettingsCommand.UpdatePlayerAutoTrainCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;

import java.time.Instant;

/** Corps de {@code update-auto-train}. */
public record UpdatePlayerAutoTrainRequest(boolean autoTrainOnTimeout) {

    public UpdatePlayerAutoTrainCommand toCommand(String userId) {
        PlayerIdentifier playerId = new PlayerIdentifier(userId);
        return UpdatePlayerAutoTrainCommand.of(playerId, playerId, autoTrainOnTimeout, Instant.now());
    }
}
