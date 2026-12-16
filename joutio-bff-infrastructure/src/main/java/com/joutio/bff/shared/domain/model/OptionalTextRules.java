package com.joutio.bff.shared.domain.model;

import org.jspecify.annotations.Nullable;

import java.util.function.Function;

/** Les textes facultatifs reçus d'un client : absents ou vides, ils ne désignent rien. */
public final class OptionalTextRules {

    private OptionalTextRules() {
    }

    /** La valeur construite depuis le texte, ou {@code null} s'il est absent ou vide. */
    public static <T> @Nullable T of(@Nullable String text, Function<String, T> factory) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return factory.apply(text);
    }
}
