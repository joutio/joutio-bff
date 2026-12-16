package com.joutio.bff.media.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;

import java.util.List;

/** Orphelins du stockage : objets déposés sans ligne {@code media_asset} et lignes sans objet. */
@QueryModel
public record AdminMediaOrphans(
        List<AdminMediaObject> objects,
        List<AdminMediaAsset> assets) {
}
