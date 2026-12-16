package com.joutio.bff.media.domain.model;

import java.util.Optional;

/**
 * Origine d'un objet du bucket : dépôt applicatif (BFF) ou image du seed ({@code wikipedia/}). Les préfixes sont la
 * seule classification fiable : le bucket ne porte pas de métadonnée d'origine.
 */
public enum MediaOrigin {

    UPLOAD("uploads/"),
    SEED("wikipedia/");

    private final String prefix;

    MediaOrigin(String prefix) {
        this.prefix = prefix;
    }

    public String prefix() {
        return prefix;
    }

    public static Optional<MediaOrigin> of(MediaObjectKey key) {
        for (MediaOrigin origin : values()) {
            if (key.value().startsWith(origin.prefix)) {
                return Optional.of(origin);
            }
        }
        return Optional.empty();
    }
}
