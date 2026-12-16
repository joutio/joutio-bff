package com.joutio.bff.media.domain.query;

import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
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

    public static UploadedMedia of(MediaAssetSnapshot asset) {
        return new UploadedMedia(asset.id().value(),
                asset.url().value(),
                asset.format().contentType(),
                asset.sizeBytes(),
                asset.dimensions().width(),
                asset.dimensions().height());
    }
}
