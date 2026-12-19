package com.joutio.bff.media.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/** Une page de l'usage du stockage par joueur. */
public record ReadMediaUsageQuery(int page, int size) implements ValueObject {

    /** La page demandée, à la taille par défaut sans taille, bornée sinon. */
    public static ReadMediaUsageQuery of(int page, int size) {
        return new ReadMediaUsageQuery(Math.max(page, 0),
                MediaRules.pageSize(size, MediaRules.DEFAULT_USAGE_SIZE, MediaRules.MAX_USAGE_SIZE));
    }
}
