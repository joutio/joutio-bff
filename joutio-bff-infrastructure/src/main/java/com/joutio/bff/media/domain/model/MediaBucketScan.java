package com.joutio.bff.media.domain.model;

import org.jmolecules.ddd.types.ValueObject;

import java.util.List;

/** Les objets du bucket lus d'un bout à l'autre ; {@code truncated} : la borne du scan a été atteinte. */
public record MediaBucketScan(List<MediaObject> objects, boolean truncated) implements ValueObject {

    public MediaBucketScan {
        objects = List.copyOf(objects);
    }
}
