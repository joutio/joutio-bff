package com.joutio.bff.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;
/** Usage du stockage média d'un joueur (nombre d'images et octets normalisés). */
@QueryModel
public record AdminMediaUsage(String uploadedBy, long assetCount, long bytes) {
}
