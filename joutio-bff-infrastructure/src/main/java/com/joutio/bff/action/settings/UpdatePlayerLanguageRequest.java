package com.joutio.bff.action.settings;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.command.PlayerSettingsCommand.UpdatePlayerLanguageCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotNull;

/** Corps de {@code PUT /api/me/settings/language}. */
public record UpdatePlayerLanguageRequest(@NotNull Language language) {

    public UpdatePlayerLanguageCommand toCommand(PlayerIdentifier playerId) {
        return UpdatePlayerLanguageCommand.of(playerId, playerId, language);
    }
}
