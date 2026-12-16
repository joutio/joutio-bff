package com.joutio.bff.media.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;

/** Bilan d'une suppression/purge d'administration : objets S3 et lignes {@code media_asset}. */
@QueryModel
public record AdminMediaDeleteResult(int deletedObjects, int deletedAssets) {
}
