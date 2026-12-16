package com.joutio.bff.catalog.infrastructure.in.declaration.progression.request;

import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.query.ProgressionQuery;
import jakarta.validation.constraints.NotBlank;

/** Paramètres de {@code player-titles} : le joueur lu. */
public record GetTitlesRequest(@NotBlank String userId) {

    public ProgressionQuery.GetTitlesQuery toQuery() {
        return new ProgressionQuery.GetTitlesQuery(new PlayerIdentifier(userId));
    }
}
