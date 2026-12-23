package com.joutio.bff.screen.topics;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicStatus;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Traduit l'écran Sujets en recherches du catalogue de theme : les noms de propriétés restent ici. */
final class TopicsSearch {

    private TopicsSearch() {
    }

    /** Les sujets publiés, restreints à ceux-ci (tous si {@code topicIds} est nul). */
    static List<FilterRequest> published(@Nullable List<String> topicIds) {
        List<FilterRequest> filters = new ArrayList<>();
        filters.add(SearchRules.equalTo("status", TopicStatus.PUBLISHED.name()));
        if (topicIds != null) {
            filters.add(SearchRules.in("topicId", topicIds));
        }
        return filters;
    }

    /** Les sujets publiés créés par ce joueur. */
    static List<FilterRequest> createdBy(String playerId) {
        List<FilterRequest> filters = published(null);
        filters.add(SearchRules.equalTo("creatorId", playerId));
        return filters;
    }

    /** Les univers comptés : la saisie et « Mes thèmes », sans les univers choisis. */
    static SearchRequest universes(List<FilterRequest> scope, @Nullable String text) {
        return SearchRules.of(scope, order(TopicsSort.POPULAR), 0, 1).withQuery(text);
    }

    /** La page demandée, restreinte aux univers choisis. */
    static SearchRequest page(List<FilterRequest> scope, @Nullable String text, List<TopicCategory> categories,
                              TopicsSort sort, PageRequest page) {
        List<FilterRequest> filters = new ArrayList<>(scope);
        if (!categories.isEmpty()) {
            filters.add(SearchRules.in("category", categories.stream().map(TopicCategory::name).toList()));
        }
        return SearchRules.of(filters, order(sort), page).withQuery(text);
    }

    private static SortRequest order(TopicsSort sort) {
        return switch (sort) {
            case POPULAR -> SearchRules.descending("followers");
            case MOST_PLAYED -> SearchRules.descending("games");
            case RECENT -> SearchRules.descending("freshAt");
        };
    }
}
