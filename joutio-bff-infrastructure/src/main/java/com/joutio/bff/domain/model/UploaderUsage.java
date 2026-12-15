package com.joutio.bff.domain.model;

import org.jmolecules.ddd.types.ValueObject;
/**
 * Usage du stockage média par joueur (volumétrie du quota) — agrégat de {@code media_asset}.
 */
public record UploaderUsage(String uploadedBy, long assetCount, long totalBytes) implements ValueObject {
}
