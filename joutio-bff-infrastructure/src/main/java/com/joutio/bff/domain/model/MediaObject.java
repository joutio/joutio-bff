package com.joutio.bff.domain.model;

import org.jmolecules.ddd.types.ValueObject;
import java.time.Instant;

/**
 * Objet présent dans le stockage média (listing d'administration) : clé, taille, date de
 * dernière modification et ETag S3.
 */
public record MediaObject(String objectKey, long sizeBytes, Instant lastModified, String etag) implements ValueObject {
}
