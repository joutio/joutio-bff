package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;

/** Quota de stockage d'un joueur : nombre d'images et octets normalisés. */
public record MediaQuota(long maxAssets, long maxBytes) implements ValueObject {

    /** Refuse ({@code 429}) une nouvelle image qui ferait dépasser le quota. */
    public void admit(UploaderUsage usage, long additionalBytes) {
        boolean tooManyAssets = usage.assetCount() >= maxAssets;
        boolean tooManyBytes = usage.totalBytes() + additionalBytes > maxBytes;
        if (tooManyAssets || tooManyBytes) {
            throw BffError.MEDIA_QUOTA_EXCEEDED.problem(
                    "quota d'images atteint (max " + maxAssets + " images / " + maxBytes + "B)");
        }
    }
}
