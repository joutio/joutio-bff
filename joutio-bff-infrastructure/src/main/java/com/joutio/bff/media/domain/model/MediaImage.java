package com.joutio.bff.media.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/** Image normalisée prête à être stockée (ré-encodée, métadonnées EXIF retirées), avec son empreinte. */
public record MediaImage(byte[] content, MediaFormat format, ImageDimensions dimensions, MediaDigest digest)
        implements ValueObject {

    public long sizeBytes() {
        return content.length;
    }

    /** La clé de l'objet dans le bucket : dérivée de l'empreinte, donc un même contenu garde la même clé. */
    public MediaObjectKey objectKey() {
        return MediaObjectKey.upload(digest, format);
    }
}
