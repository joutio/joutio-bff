package com.joutio.bff.media.domain.query;

import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
import com.joutio.bff.media.domain.model.MediaObject;
import com.joutio.bff.media.domain.model.MediaPublicBase;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * Un objet du bucket pour la console : origine (dépôt, seed), URL publique, volumétrie, lignes {@code media_asset} et
 * références métier ; {@code referenceCount} est nul si la vérification entre services est indisponible (le listing
 * reste servi).
 */
@QueryModel
public record AdminMediaObject(
        String key,
        String origin,
        String url,
        long sizeBytes,
        Instant lastModified,
        int assetCount,
        List<String> uploaders,
        @Nullable Long referenceCount) {

    public static AdminMediaObject of(MediaObject object,
                                      MediaPublicBase publicBase,
                                      List<MediaAssetSnapshot> assets,
                                      @Nullable Long referenceCount) {
        List<String> uploaders = assets.stream()
                .map(asset -> asset.uploadedBy().value())
                .distinct()
                .toList();
        return new AdminMediaObject(object.key().value(),
                object.key().originLabel(),
                publicBase.urlOf(object.key()).value(),
                object.sizeBytes(),
                object.lastModified(),
                assets.size(),
                uploaders,
                referenceCount);
    }
}
