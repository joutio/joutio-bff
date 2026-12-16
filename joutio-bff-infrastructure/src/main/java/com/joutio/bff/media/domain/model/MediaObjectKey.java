package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Optional;

/** Clé d'un objet du bucket média ({@code uploads/…} pour un dépôt, {@code wikipedia/…} pour le seed). */
public record MediaObjectKey(String value) implements ValueObject {

    public MediaObjectKey {
        if (value == null || value.isBlank()) {
            throw BffError.INVALID_MEDIA_ADMIN_REQUEST.problem("la clé d'objet est requise");
        }
    }

    /** La clé d'une image déposée : préfixe des dépôts, début de l'empreinte et extension du format. */
    public static MediaObjectKey upload(MediaDigest digest, MediaFormat format) {
        String digestPrefix = digest.value().substring(0, MediaRules.OBJECT_KEY_DIGEST_LENGTH);
        return new MediaObjectKey(MediaOrigin.UPLOAD.prefix() + digestPrefix + format.extension());
    }

    /** L'origine de l'objet, lue dans le préfixe de sa clé. */
    public Optional<MediaOrigin> origin() {
        return MediaOrigin.of(this);
    }

    /** Le libellé de l'origine servi à la console ({@code OTHER} hors dépôts et seed). */
    public String originLabel() {
        return origin().map(MediaOrigin::name).orElse(MediaRules.OTHER_ORIGIN);
    }
}
