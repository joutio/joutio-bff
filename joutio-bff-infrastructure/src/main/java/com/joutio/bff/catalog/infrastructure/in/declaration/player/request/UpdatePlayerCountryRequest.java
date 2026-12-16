package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerCountryCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.CountryCode;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code update-country} : code ISO 3166-1 alpha-2 ; {@code country} absent efface le pays. */
public record UpdatePlayerCountryRequest(@Nullable String country) {

    public UpdatePlayerCountryCommand toCommand(String userId) {
        PlayerIdentifier playerId = new PlayerIdentifier(userId);
        return UpdatePlayerCountryCommand.of(
                playerId,
                playerId,
                OptionalTextRules.of(country, CountryCode::new),
                Instant.now());
    }
}
