package com.joutio.bff.share.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/** Image d'aperçu (Open Graph) d'une page de partage sans bannière ni couverture. */
public record ShareDefaultImage(String url) implements ValueObject {
}
