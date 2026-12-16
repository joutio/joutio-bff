package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.ProfileQuery;
import jakarta.validation.constraints.NotBlank;

/** Paramètres de {@code pseudonym-availability} : le pseudonyme en saisie. */
public record CheckPseudonymAvailabilityRequest(@NotBlank String value) {

    /** Le pseudonyme actuel du lecteur est « disponible ». */
    public ProfileQuery.CheckPseudonymAvailabilityQuery toQuery(String userId) {
        return new ProfileQuery.CheckPseudonymAvailabilityQuery(value, new PlayerIdentifier(userId));
    }
}
