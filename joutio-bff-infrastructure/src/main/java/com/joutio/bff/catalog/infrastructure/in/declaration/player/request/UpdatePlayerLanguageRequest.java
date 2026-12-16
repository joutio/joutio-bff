package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.command.PlayerSettingsCommand.UpdatePlayerLanguageCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** Corps de {@code update-language}. */
public record UpdatePlayerLanguageRequest(@NotNull Language language) {

    public UpdatePlayerLanguageCommand toCommand(String userId) {
        PlayerIdentifier playerId = new PlayerIdentifier(userId);
        return UpdatePlayerLanguageCommand.of(playerId, playerId, language, Instant.now());
    }
}
