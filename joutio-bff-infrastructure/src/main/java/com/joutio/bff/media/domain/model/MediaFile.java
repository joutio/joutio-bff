package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;

/** Le fichier envoyé par le joueur, tel quel, avant normalisation : jamais vide. */
public record MediaFile(byte[] content) implements ValueObject {

    public MediaFile {
        if (content == null || content.length == 0) {
            throw BffError.MEDIA_FILE_MISSING.problem();
        }
    }

    public long sizeBytes() {
        return content.length;
    }
}
