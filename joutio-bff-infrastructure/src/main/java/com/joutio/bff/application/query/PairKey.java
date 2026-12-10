package com.joutio.bff.application.query;

import com.joutio.bff.application.problem.BffError;

/**
 * Clé d'une ressource qui relie deux ids, {@code a:b} : une relation ({@code lecteur:cible}), la progression d'un joueur
 * dans un sujet ({@code joueur:sujet}), ce qu'une partie lui a rapporté ({@code joueur:partie}).
 */
public record PairKey(String first, String second) {

    private static final char SEPARATOR = ':';

    public static PairKey parse(String key) {
        int separator = key.indexOf(SEPARATOR);
        if (separator <= 0 || separator == key.length() - 1) {
            throw BffError.INVALID_REQUEST_PARAMETER.problem("Expected a key a:b").with("key", key);
        }
        return new PairKey(key.substring(0, separator), key.substring(separator + 1));
    }
}
