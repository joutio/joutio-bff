package com.joutio.bff.action.profile;

import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerCountryCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.CountryCode;
import jakarta.validation.constraints.NotBlank;

/** Corps de {@code PUT /api/me/profile/country} : un code ISO 3166-1 alpha-2 ; l'effacer est {@code DELETE}. */
public record UpdatePlayerCountryRequest(@NotBlank String country) {

    public UpdatePlayerCountryCommand toCommand(PlayerIdentifier playerId) {
        return UpdatePlayerCountryCommand.of(playerId, playerId, new CountryCode(country));
    }
}
