package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;

/** Largeur et hauteur d'une image, en pixels, toujours positives. */
public record ImageDimensions(int width, int height) implements ValueObject {

    public ImageDimensions {
        if (width <= 0 || height <= 0) {
            throw BffError.MEDIA_INVALID_IMAGE.problem("dimensions inadmissibles (" + width + "x" + height + ")");
        }
    }
}
