package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.theme.domain.model.MediaUrl;
import org.jmolecules.ddd.types.ValueObject;

/** Base publique des objets (Ingress {@code media.}) : l'URL d'un objet est cette base suivie de sa clé. */
public record MediaPublicBase(String value) implements ValueObject {

    public MediaPublicBase {
        if (value == null || value.isBlank()) {
            throw BffError.MEDIA_STORAGE_UNAVAILABLE.problem("URL publique des médias non configurée");
        }
    }

    /** L'URL publique, immuable, d'un objet. */
    public MediaUrl urlOf(MediaObjectKey key) {
        if (value.endsWith("/")) {
            return new MediaUrl(value + key.value());
        }
        return new MediaUrl(value + "/" + key.value());
    }
}
