package com.joutio.bff.media.domain.query;

import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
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

    public static AdminMediaAsset of(MediaAssetSnapshot asset) {
        return new AdminMediaAsset(asset.id().value(),
                asset.objectKey().value(),
                asset.url().value(),
                asset.uploadedBy().value(),
                asset.sizeBytes(),
                asset.createdAt());
    }
}
