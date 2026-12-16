package com.joutio.bff.media.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;

/**
 * Bilan d'une purge d'orphelins : objets S3 supprimés, lignes {@code media_asset} supprimées et
 * objets conservés car encore référencés par une entité métier.
 */
@QueryModel
public record AdminMediaPurge(int deletedObjects, int deletedAssets, int skippedReferenced) {
}
