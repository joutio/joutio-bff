package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.topic.domain.model.BrowseTopicsQuery;
import com.joutio.bff.topic.domain.model.TopicSort;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.model.TopicCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/** Paramètres de {@code topics} : une page du catalogue publié, filtrée et triée. */
public record BrowseTopicsRequest(@Nullable String q,
                                  @Nullable TopicCategory category,
                                  @Nullable Boolean followed,
                                  @Nullable TopicSort sort,
                                  @Nullable @Min(0) Integer page,
                                  @Nullable @Min(1) @Max(100) Integer size) {

    public BrowseTopicsQuery toQuery(String userId) {
        return BrowseTopicsQuery.of(
                new PlayerIdentifier(userId),
                q,
                category,
                followed,
                sort,
                page,
                size);
    }
}
