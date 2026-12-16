package com.joutio.bff.media.domain.query;

import com.joutio.bff.media.domain.model.MediaObject;
import com.joutio.bff.media.domain.model.MediaPublicBase;
import com.joutio.identity.domain.identifier.UserIdentifier;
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

    /** {@code assetUploaders} : l'auteur de chaque ligne {@code media_asset} de l'objet. */
    public static AdminMediaObject of(MediaObject object,
                                      MediaPublicBase publicBase,
                                      List<UserIdentifier> assetUploaders,
                                      @Nullable Long referenceCount) {
        List<String> uploaders = assetUploaders.stream()
                .map(UserIdentifier::value)
                .distinct()
                .toList();
        return new AdminMediaObject(object.key().value(),
                object.key().originLabel(),
                publicBase.urlOf(object.key()).value(),
                object.sizeBytes(),
                object.lastModified(),
                assetUploaders.size(),
                uploaders,
                referenceCount);
    }
}
