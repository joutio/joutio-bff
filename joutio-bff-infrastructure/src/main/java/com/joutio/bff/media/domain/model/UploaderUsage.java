package com.joutio.bff.media.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Usage du stockage média d'un joueur : nombre d'images et octets normalisés stockés. */
public record UploaderUsage(UserIdentifier uploadedBy, long assetCount, long totalBytes) implements ValueObject {
}
