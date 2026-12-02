package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.infrastructure.out.media.MediaProperties;

/** Construction de l'URL publique d'un objet média (base publique + clé). */
final class MediaPublicUrl {

    private MediaPublicUrl() {
    }

    static String urlFor(MediaProperties properties, String objectKey) {
        String base = properties.publicBaseUrl();
        if (base == null || base.isBlank()) {
            throw BffError.MEDIA_STORAGE_UNAVAILABLE.problem("URL publique des médias non configurée");
        }
        return base.endsWith("/") ? base + objectKey : base + "/" + objectKey;
    }
}
