package com.joutio.bff.catalog.infrastructure.in.declaration.game.request;

import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.query.GameQuery;
import jakarta.validation.constraints.NotBlank;

/** Paramètres de {@code head-to-head} : le bilan de {@code userId} contre {@code against}. */
public record GetHeadToHeadRequest(@NotBlank String userId, @NotBlank String against) {

    public GameQuery.GetHeadToHeadQuery toQuery() {
        return new GameQuery.GetHeadToHeadQuery(
                new PlayerIdentifier(userId),
                new PlayerIdentifier(against));
    }
}
