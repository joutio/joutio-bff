package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Curseur de pagination du listing du bucket, rendu tel quel par le stockage. */
public record MediaObjectCursor(String value) implements ValueObject {

    public MediaObjectCursor {
        if (value == null || value.isBlank()) {
            throw BffError.INVALID_MEDIA_ADMIN_REQUEST.problem("le curseur est vide");
        }
    }

    /** Le curseur d'un paramètre facultatif ({@code null} s'il est absent ou vide). */
    public static @Nullable MediaObjectCursor ofNullable(@Nullable String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return new MediaObjectCursor(value);
    }
}
