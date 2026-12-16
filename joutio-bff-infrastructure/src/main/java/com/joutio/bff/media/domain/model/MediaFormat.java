package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;

/** Format d'une image normalisée : JPEG si elle est opaque, PNG si elle a de la transparence. */
public enum MediaFormat {

    JPEG("image/jpeg", ".jpg"),
    PNG("image/png", ".png");

    private final String contentType;
    private final String extension;

    MediaFormat(String contentType, String extension) {
        this.contentType = contentType;
        this.extension = extension;
    }

    public String contentType() {
        return contentType;
    }

    public String extension() {
        return extension;
    }

    /** Le format d'un type de contenu enregistré. */
    public static MediaFormat ofContentType(String contentType) {
        for (MediaFormat format : values()) {
            if (format.contentType.equals(contentType)) {
                return format;
            }
        }
        throw BffError.MEDIA_UNSUPPORTED_FORMAT.problem();
    }
}
