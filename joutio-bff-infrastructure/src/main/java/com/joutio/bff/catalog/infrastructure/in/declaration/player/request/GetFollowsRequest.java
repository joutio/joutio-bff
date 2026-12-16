package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.bff.catalog.domain.model.FollowDirection;
import com.joutio.bff.catalog.domain.model.FollowSearchRules;
import com.joutio.player.domain.query.RelationQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

/** Paramètres de {@code following} et {@code followers} : les suivis d'un joueur, les plus récents d'abord. */
public record GetFollowsRequest(@NotBlank String userId,
                                @Nullable @Min(0) Integer page,
                                @Nullable @Min(1) @Max(100) Integer size) {

    /** Les suivis de {@code userId} dans ce sens. */
    public RelationQuery.GetFollowsQuery toQuery(FollowDirection direction) {
        return new RelationQuery.GetFollowsQuery(FollowSearchRules.follows(direction, userId, page, size));
    }
}
