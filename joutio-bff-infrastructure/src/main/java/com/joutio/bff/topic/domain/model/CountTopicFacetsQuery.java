package com.joutio.bff.topic.domain.model;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Les facettes du catalogue demandées par un lecteur ({@code topic-facets}) : toutes catégories confondues. */
public record CountTopicFacetsQuery(TopicFilter filter) implements ValueObject {

    /** Le texte cherché, et les seuls sujets suivis sur demande. */
    public static CountTopicFacetsQuery of(PlayerIdentifier viewerId,
                                           @Nullable String text,
                                           @Nullable Boolean followedOnly) {
        return new CountTopicFacetsQuery(new TopicFilter(
                viewerId,
                text,
                null,
                Boolean.TRUE.equals(followedOnly)));
    }
}
