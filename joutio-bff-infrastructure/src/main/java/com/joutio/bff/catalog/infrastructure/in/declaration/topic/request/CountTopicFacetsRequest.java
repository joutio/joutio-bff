package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.topic.domain.model.CountTopicFacetsQuery;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jspecify.annotations.Nullable;

/** Paramètres de {@code topic-facets} : le texte cherché, et les seuls sujets suivis sur demande. */
public record CountTopicFacetsRequest(@Nullable String q, @Nullable Boolean followed) {

    public CountTopicFacetsQuery toQuery(String userId) {
        return CountTopicFacetsQuery.of(new PlayerIdentifier(userId), q, followed);
    }
}
