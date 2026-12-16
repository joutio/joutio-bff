package com.joutio.bff.catalog.domain.model;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/** Les suivis d'un joueur dans un sens ({@code following}, {@code followers}) : les plus récents d'abord, page de 20. */
public final class FollowSearchRules {

    private static final int DEFAULT_SIZE = 20;

    private FollowSearchRules() {
    }

    public static SearchRequest follows(FollowDirection direction,
                                        String userId,
                                        @Nullable Integer page,
                                        @Nullable Integer size) {
        return SearchRules.of(
                List.of(SearchRules.equalTo(direction.property(), userId)),
                SearchRules.descending("changedAt"),
                Objects.requireNonNullElse(page, 0),
                Objects.requireNonNullElse(size, DEFAULT_SIZE));
    }
}
