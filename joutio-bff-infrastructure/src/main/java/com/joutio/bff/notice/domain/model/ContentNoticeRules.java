package com.joutio.bff.notice.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jspecify.annotations.Nullable;

import java.time.Duration;

/** Règles des notifications de contenu. */
public final class ContentNoticeRules {

    /** Notifications acceptées par adresse IP sur {@link #THROTTLE_WINDOW}. */
    public static final int MAX_PER_WINDOW = 5;
    public static final Duration THROTTLE_WINDOW = Duration.ofHours(1);
    /** Taille de page maximale de la file de la console. */
    public static final int MAX_PAGE_SIZE = 100;

    private ContentNoticeRules() {
    }

    static String required(@Nullable String value, String field) {
        if (value == null || value.isBlank()) {
            throw BffError.INVALID_CONTENT_NOTICE.problem(field + " is required");
        }
        return value.trim();
    }

    static void present(@Nullable Object value, String field) {
        if (value == null) {
            throw BffError.INVALID_CONTENT_NOTICE.problem(field + " is required");
        }
    }

    /** Le champ piège du formulaire, invisible pour un humain, a été rempli : l'envoi vient d'un robot. */
    public static boolean trapFilled(@Nullable String trap) {
        return trap != null && !trap.isBlank();
    }

    static @Nullable String optional(@Nullable String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
