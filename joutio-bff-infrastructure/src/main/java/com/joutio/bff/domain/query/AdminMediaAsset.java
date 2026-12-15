package com.joutio.bff.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;
import java.time.Instant;
import java.util.UUID;

/** Ligne {@code media_asset} sans objet correspondant dans le bucket (référence fantôme). */
@QueryModel
public record AdminMediaAsset(
        UUID id,
        String objectKey,
        String url,
        String uploadedBy,
        long sizeBytes,
        Instant createdAt) {
}
