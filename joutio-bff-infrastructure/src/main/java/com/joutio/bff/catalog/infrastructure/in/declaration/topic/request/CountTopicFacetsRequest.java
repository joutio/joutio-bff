package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.topic.domain.model.CountTopicFacetsQuery;
import org.jspecify.annotations.Nullable;

/** Paramètres de {@code topic-facets} : le texte cherché, et les seuls sujets suivis sur demande. */
public record CountTopicFacetsRequest(@Nullable String q, @Nullable Boolean followed) {

    public CountTopicFacetsQuery toQuery(SessionPlayer player) {
        return CountTopicFacetsQuery.of(player.playerId(), q, followed);
    }
}
