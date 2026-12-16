package com.joutio.bff.media.domain.model;

import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Page du listing du bucket : {@code next} est présent tant qu'il reste des objets. */
public record MediaObjectPage(List<MediaObject> objects, @Nullable MediaObjectCursor next) implements ValueObject {

    public MediaObjectPage {
        objects = List.copyOf(objects);
    }
}
