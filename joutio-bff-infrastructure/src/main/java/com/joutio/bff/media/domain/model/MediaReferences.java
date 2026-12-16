package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.theme.domain.model.MediaUrl;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Map;

/** Nombre d'éléments métier (sujets, questions, profils) qui référencent chaque URL d'image. */
public record MediaReferences(Map<MediaUrl, Long> counts) implements ValueObject {

    public static final MediaReferences NONE = new MediaReferences(Map.of());

    public MediaReferences {
        counts = Map.copyOf(counts);
    }

    /** Les références d'une URL (0 si aucune). */
    public long of(MediaUrl url) {
        return counts.getOrDefault(url, 0L);
    }

    /** Refuse ({@code 409}) la suppression d'un objet encore référencé, sauf suppression forcée. */
    public void admitDeletion(MediaObjectKey key, MediaUrl url, boolean force) {
        long referenceCount = of(url);
        if (referenceCount > 0 && !force) {
            throw BffError.MEDIA_OBJECT_REFERENCED.problem()
                    .with("objectKey", key.value())
                    .with("references", referenceCount);
        }
    }
}
