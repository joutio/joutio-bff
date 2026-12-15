package com.joutio.bff.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;
import java.util.UUID;

/**
 * Référence publique d'une image stockée : URL immuable servie par l'Ingress `media.`
 * (bucket MinIO `joutio-media`). À attacher aux entités via les endpoints `image-url`/bannière.
 */
@QueryModel
public record UploadedMedia(
        UUID id,
        String url,
        String contentType,
        long sizeBytes,
        int width,
        int height) {
}
