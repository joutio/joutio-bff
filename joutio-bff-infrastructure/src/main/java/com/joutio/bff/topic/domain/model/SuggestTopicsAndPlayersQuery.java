package com.joutio.bff.topic.domain.model;

import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/** La recherche globale ({@code suggestions}) : le texte saisi et le nombre de suggestions par type (8 par défaut). */
public record SuggestTopicsAndPlayersQuery(String text, int limit) implements ValueObject {

    private static final int DEFAULT_LIMIT = 8;

    public SuggestTopicsAndPlayersQuery {
        Objects.requireNonNull(text);
    }

    public static SuggestTopicsAndPlayersQuery of(String text, @Nullable Integer limit) {
        return new SuggestTopicsAndPlayersQuery(text, Objects.requireNonNullElse(limit, DEFAULT_LIMIT));
    }
}
