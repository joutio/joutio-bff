package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.topic.domain.model.SuggestTopicsAndPlayersQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

/** Paramètres de {@code suggestions} : le texte de la recherche globale et le nombre de suggestions par type. */
public record SuggestTopicsAndPlayersRequest(@NotBlank String q, @Nullable @Min(1) @Max(20) Integer limit) {

    public SuggestTopicsAndPlayersQuery toQuery() {
        return SuggestTopicsAndPlayersQuery.of(q, limit);
    }
}
