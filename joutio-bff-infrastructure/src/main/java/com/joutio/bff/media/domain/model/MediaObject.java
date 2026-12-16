package com.joutio.bff.media.domain.model;

import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Objet présent dans le bucket média : clé, taille, date de dernière modification et ETag S3. */
public record MediaObject(MediaObjectKey key, long sizeBytes, Instant lastModified, @Nullable String etag)
        implements ValueObject {
}
