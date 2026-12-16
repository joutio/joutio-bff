package com.joutio.bff.media.domain.query;

import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.ImageDimensions;
import com.joutio.bff.media.domain.model.MediaFormat;
import com.joutio.theme.domain.model.MediaUrl;
import org.jmolecules.architecture.cqrs.QueryModel;

import java.util.UUID;

/**
 * Référence publique d'une image stockée : URL immuable servie par l'Ingress {@code media.} (bucket MinIO
 * {@code joutio-media}), à attacher aux entités par les commandes d'image et de bannière.
 */
@QueryModel
public record UploadedMedia(
        UUID id,
        String url,
        String contentType,
        long sizeBytes,
        int width,
        int height) {

    public static UploadedMedia of(MediaAssetIdentifier id,
                                   MediaUrl url,
                                   MediaFormat format,
                                   long sizeBytes,
                                   ImageDimensions dimensions) {
        return new UploadedMedia(id.value(),
                url.value(),
                format.contentType(),
                sizeBytes,
                dimensions.width(),
                dimensions.height());
    }
}
