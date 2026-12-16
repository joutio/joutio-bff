package com.joutio.bff.media.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Collection;

/** Usage du stockage média d'un joueur : nombre d'images et octets normalisés stockés. */
public record UploaderUsage(UserIdentifier uploadedBy, long assetCount, long totalBytes) implements ValueObject {

    /** L'usage d'un joueur, compté sur ses images. */
    public static UploaderUsage of(UserIdentifier uploadedBy, Collection<MediaAssetSnapshot> assets) {
        long totalBytes = assets.stream()
                .mapToLong(MediaAssetSnapshot::sizeBytes)
                .sum();
        return new UploaderUsage(uploadedBy, assets.size(), totalBytes);
    }
}
