package com.joutio.bff.domain.model;

import org.jmolecules.ddd.types.ValueObject;
import java.util.List;

/**
 * Page de listing du stockage : {@code nextContinuationToken} non nul tant qu'il reste des objets.
 */
public record MediaObjectPage(List<MediaObject> objects, String nextContinuationToken) implements ValueObject {
}
