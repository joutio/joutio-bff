package com.joutio.bff.moderation.domain.model;

import com.joutio.player.domain.query.ProfileQuery;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/** La recherche par pseudonyme de la console ({@code admin-player-suggestions}) : 20 joueurs par défaut. */
public final class ProfileSuggestionRules {

    private static final int DEFAULT_LIMIT = 20;

    private ProfileSuggestionRules() {
    }

    /** Le texte saisi, sans ses espaces de bord. */
    public static ProfileQuery.GetProfileSuggestionsQuery query(String text, @Nullable Integer limit) {
        return new ProfileQuery.GetProfileSuggestionsQuery(
                text.trim(),
                Objects.requireNonNullElse(limit, DEFAULT_LIMIT));
    }
}
