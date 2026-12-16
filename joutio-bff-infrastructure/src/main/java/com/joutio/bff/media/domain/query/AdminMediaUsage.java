package com.joutio.bff.media.domain.query;

import com.joutio.bff.media.domain.model.UploaderUsage;
import org.jmolecules.architecture.cqrs.QueryModel;

/** Usage du stockage média d'un joueur (nombre d'images et octets normalisés). */
@QueryModel
public record AdminMediaUsage(String uploadedBy, long assetCount, long bytes) {

    public static AdminMediaUsage of(UploaderUsage usage) {
        return new AdminMediaUsage(usage.uploadedBy().value(), usage.assetCount(), usage.totalBytes());
    }
}
