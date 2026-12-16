package com.joutio.bff.topic.domain.model;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.model.TopicCategory;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Une page du catalogue publié demandée par un lecteur ({@code topics}) : ses filtres, le tri ({@code POPULAR} par
 * défaut) et la page (24 sujets par défaut).
 */
public record BrowseTopicsQuery(TopicFilter filter, TopicSort sort, int page, int size) implements ValueObject {

    private static final int DEFAULT_SIZE = 24;

    public BrowseTopicsQuery {
        Objects.requireNonNull(filter);
        Objects.requireNonNull(sort);
    }

    /** La page demandée ; les paramètres absents prennent leur valeur par défaut. */
    public static BrowseTopicsQuery of(PlayerIdentifier viewerId,
                                       @Nullable String text,
                                       @Nullable TopicCategory category,
                                       @Nullable Boolean followedOnly,
                                       @Nullable TopicSort sort,
                                       @Nullable Integer page,
                                       @Nullable Integer size) {
        TopicFilter filter = new TopicFilter(
                viewerId,
                text,
                category,
                Boolean.TRUE.equals(followedOnly));
        return new BrowseTopicsQuery(
                filter,
                Objects.requireNonNullElse(sort, TopicSort.POPULAR),
                Objects.requireNonNullElse(page, 0),
                Objects.requireNonNullElse(size, DEFAULT_SIZE));
    }
}
