package com.joutio.bff.action.settings;

import com.joutio.player.domain.command.PlayerSettingsCommand.UpdatePlayerAutoTrainCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;

/** Corps de {@code PUT /api/me/settings/auto-train} : un entraînement contre le bot quand l'appariement n'aboutit pas. */
public record UpdatePlayerAutoTrainRequest(boolean enabled) {

    public UpdatePlayerAutoTrainCommand toCommand(PlayerIdentifier playerId) {
        return UpdatePlayerAutoTrainCommand.of(playerId, playerId, enabled);
    }
}
