package com.joutio.bff.screen.history;

import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** La recherche dans l'historique d'un joueur, chez game : les filtres absents ne restreignent rien. */
final class HistorySearch {

    private HistorySearch() {
    }

    static SearchRequest of(HistoryScreenRequest request) {
        List<FilterRequest> filters = new ArrayList<>();
        if (request.topicId() != null) {
            filters.add(SearchRules.equalTo("topicId", request.topicId()));
        }
        if (request.opponentId() != null) {
            filters.add(SearchRules.equalTo("opponentId", request.opponentId()));
        }
        if (request.opponentType() != null) {
            filters.add(SearchRules.equalTo("opponentType", request.opponentType().name()));
        }
        if (request.outcome() != null) {
            filters.add(SearchRules.equalTo("outcome", request.outcome().name()));
        }
        SortRequest order = switch (Objects.requireNonNullElse(request.sort(), HistorySort.RECENT)) {
            case RECENT -> SearchRules.descending("createdAt");
            case OLDEST -> SearchRules.ascending("createdAt");
            case SCORE -> SearchRules.descending("score");
        };
        return SearchRules.of(filters, order, ScreenPages.of(request.page(), request.size()));
    }
}
