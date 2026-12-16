package com.joutio.bff.catalog.infrastructure.in.declaration.progression.request;

import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.query.ProgressionQuery;
import jakarta.validation.constraints.NotBlank;

/** Paramètres de {@code player-badges} : le joueur lu. */
public record GetBadgeCollectionRequest(@NotBlank String userId) {

    public ProgressionQuery.GetBadgeCollectionQuery toQuery() {
        return new ProgressionQuery.GetBadgeCollectionQuery(new PlayerIdentifier(userId));
    }
}
