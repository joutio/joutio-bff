package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.moderation.domain.model.ProfileSuggestionRules;
import com.joutio.player.domain.query.ProfileQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

/** Paramètres de {@code admin-player-suggestions} : la recherche par pseudonyme chez player. */
public record GetProfileSuggestionsRequest(@NotBlank String q, @Nullable @Min(1) @Max(50) Integer limit) {

    public ProfileQuery.GetProfileSuggestionsQuery toQuery() {
        return ProfileSuggestionRules.query(q, limit);
    }
}
