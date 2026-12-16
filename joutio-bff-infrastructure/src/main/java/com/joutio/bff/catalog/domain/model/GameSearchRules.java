package com.joutio.bff.catalog.domain.model;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.query.GameOutcome;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** La recherche dans l'historique d'un joueur ({@code player-games}) : filtres facultatifs, tri, page de 20. */
public final class GameSearchRules {

    private static final int DEFAULT_SIZE = 20;

    private GameSearchRules() {
    }

    /** Les filtres absents ne restreignent rien ; les plus récentes d'abord par défaut. */
    public static SearchRequest playerHistory(@Nullable String topicId,
                                              @Nullable String opponentId,
                                              @Nullable PlayerType opponentType,
                                              @Nullable GameOutcome outcome,
                                              @Nullable GameHistorySort sort,
                                              @Nullable Integer page,
                                              @Nullable Integer size) {
        List<FilterRequest> filters = new ArrayList<>();
        if (topicId != null) {
            filters.add(SearchRules.equalTo("topicId", topicId));
        }
        if (opponentId != null) {
            filters.add(SearchRules.equalTo("opponentId", opponentId));
        }
        if (opponentType != null) {
            filters.add(SearchRules.equalTo("opponentType", opponentType.name()));
        }
        if (outcome != null) {
            filters.add(SearchRules.equalTo("outcome", outcome.name()));
        }
        GameHistorySort chosenSort = Objects.requireNonNullElse(sort, GameHistorySort.RECENT);
        SortRequest order = switch (chosenSort) {
            case RECENT -> SearchRules.descending("createdAt");
            case OLDEST -> SearchRules.ascending("createdAt");
            case SCORE -> SearchRules.descending("score");
        };
        return SearchRules.of(
                filters,
                order,
                Objects.requireNonNullElse(page, 0),
                Objects.requireNonNullElse(size, DEFAULT_SIZE));
    }
}
