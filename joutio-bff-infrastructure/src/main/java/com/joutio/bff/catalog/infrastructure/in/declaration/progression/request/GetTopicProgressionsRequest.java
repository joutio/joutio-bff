package com.joutio.bff.catalog.infrastructure.in.declaration.progression.request;

import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.query.ProgressionQuery;
import jakarta.validation.constraints.NotBlank;

/** Paramètres de {@code played-topics} : le joueur lu. */
public record GetTopicProgressionsRequest(@NotBlank String userId) {

    public ProgressionQuery.GetTopicProgressionsQuery toQuery() {
        return new ProgressionQuery.GetTopicProgressionsQuery(new PlayerIdentifier(userId));
    }
}
