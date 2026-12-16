package com.joutio.bff.topic.domain.model;

import com.joutio.theme.domain.model.MediaUrl;
import org.jspecify.annotations.Nullable;

/** Les images d'un sujet ou d'une question, reçues en URL facultative. */
public final class MediaUrlRules {

    private MediaUrlRules() {
    }

    /** Une URL absente ou vide : pas d'image. */
    public static @Nullable MediaUrl of(@Nullable String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        return new MediaUrl(url.trim());
    }
}
