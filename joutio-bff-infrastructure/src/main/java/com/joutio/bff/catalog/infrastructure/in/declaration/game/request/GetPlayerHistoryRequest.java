package com.joutio.bff.catalog.infrastructure.in.declaration.game.request;

import com.joutio.bff.catalog.domain.model.GameHistorySort;
import com.joutio.bff.catalog.domain.model.GameSearchRules;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.query.GameOutcome;
import com.joutio.game.domain.query.GameQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

/** Paramètres de {@code player-games} : filtres et tri appliqués par game, la pagination reste exacte. */
public record GetPlayerHistoryRequest(@NotBlank String userId,
                                      @Nullable String topicId,
                                      @Nullable String opponentId,
                                      @Nullable PlayerType opponentType,
                                      @Nullable GameOutcome outcome,
                                      @Nullable GameHistorySort sort,
                                      @Nullable @Min(0) Integer page,
                                      @Nullable @Min(1) @Max(100) Integer size) {

    public GameQuery.GetPlayerHistoryQuery toQuery() {
        return new GameQuery.GetPlayerHistoryQuery(
                new PlayerIdentifier(userId),
                GameSearchRules.playerHistory(topicId, opponentId, opponentType, outcome, sort, page, size));
    }
}
