package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;

/** Empreinte SHA-256 (hexadécimale) du contenu normalisé : clé de déduplication d'une image. */
public record MediaDigest(String value) implements ValueObject {

    public MediaDigest {
        if (value == null || value.isBlank()) {
            throw BffError.MEDIA_INVALID_IMAGE.problem("empreinte de l'image absente");
        }
    }
}
