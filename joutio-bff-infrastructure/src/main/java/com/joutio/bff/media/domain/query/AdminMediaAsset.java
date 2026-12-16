package com.joutio.bff.media.domain.query;

import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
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

    public static AdminMediaAsset of(MediaAssetIdentifier id,
                                     MediaObjectKey objectKey,
                                     MediaUrl url,
                                     UserIdentifier uploadedBy,
                                     long sizeBytes,
                                     Instant createdAt) {
        return new AdminMediaAsset(id.value(),
                objectKey.value(),
                url.value(),
                uploadedBy.value(),
                sizeBytes,
                createdAt);
    }
}
