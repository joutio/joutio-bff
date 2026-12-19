package com.joutio.bff.media.domain.model;

import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Une page d'objets du bucket pour la console : d'une origine ({@code null} : toutes) dont la clé contient
 * {@code search} ({@code null} : tous), après {@code cursor}.
 */
public record ListMediaObjectsQuery(@Nullable MediaOrigin origin,
                                    @Nullable String search,
                                    @Nullable MediaObjectCursor cursor,
                                    int size) implements ValueObject {

    /** La page demandée, à la taille par défaut sans taille, bornée sinon. */
    public static ListMediaObjectsQuery of(@Nullable MediaOrigin origin,
                                           @Nullable String search,
                                           @Nullable MediaObjectCursor cursor,
                                           int size) {
        return new ListMediaObjectsQuery(origin, search, cursor,
                MediaRules.pageSize(size, MediaRules.DEFAULT_LIST_SIZE, MediaRules.MAX_LIST_SIZE));
    }
}
