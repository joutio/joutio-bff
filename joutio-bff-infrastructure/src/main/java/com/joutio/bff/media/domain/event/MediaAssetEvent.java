package com.joutio.bff.media.domain.event;

import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.ImageDimensions;
import com.joutio.bff.media.domain.model.MediaDigest;
import com.joutio.bff.media.domain.model.MediaFormat;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaRightsDeclaration;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Les événements d'une image déposée. */
public sealed interface MediaAssetEvent extends DomainEvent {

    MediaAssetIdentifier mediaId();

    /** Une image déposée, normalisée et rangée sous la clé de son empreinte. */
    record MediaUploadedEvent(
            MediaAssetIdentifier mediaId,
            UserIdentifier uploadedBy,
            MediaObjectKey objectKey,
            MediaUrl url,
            MediaFormat format,
            long sizeBytes,
            ImageDimensions dimensions,
            MediaDigest digest,
            Instant uploadedAt,
            @Nullable MediaRightsDeclaration rightsDeclaration) implements MediaAssetEvent {
    }

    /** Une image supprimée ; l'objet de sa clé peut rester servi s'il est partagé. */
    record MediaAssetDeletedEvent(MediaAssetIdentifier mediaId, MediaObjectKey objectKey) implements MediaAssetEvent {
    }
}
