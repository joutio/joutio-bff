package com.joutio.bff.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;
import java.util.List;

/** Orphelins du stockage : objets S3 sans ligne {@code media_asset} et lignes sans objet S3. */
@QueryModel
public record AdminMediaOrphans(
        List<AdminMediaObject> objects,
        List<AdminMediaAsset> assets) {
}
