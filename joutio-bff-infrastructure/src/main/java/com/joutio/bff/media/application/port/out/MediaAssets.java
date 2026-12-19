package com.joutio.bff.media.application.port.out;

import com.joutio.bff.media.application.aggregate.MediaAsset;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.MediaDigest;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jmolecules.ddd.types.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Les images déposées (table {@code media_asset}). {@code save} contrôle la version que l'image a été restaurée avec
 * (conflit : {@code BffError.AGGREGATE_VERSION_CONFLICT}) et retire la ligne d'une image supprimée.
 */
@SecondaryPort
public interface MediaAssets extends Repository<MediaAsset, MediaAssetIdentifier> {

    void save(MediaAsset asset);

    Optional<MediaAsset> findById(MediaAssetIdentifier id);

    /** Déduplication : un même contenu n'est stocké qu'une fois par joueur. */
    Optional<MediaAsset> findByDigestAndUploader(MediaDigest digest, UserIdentifier uploadedBy);

    /** Les images d'un joueur (quota, suppression du compte). */
    List<MediaAsset> findByUploader(UserIdentifier uploadedBy);

    /** Les lignes qui partagent une clé d'objet (déduplication entre joueurs). */
    List<MediaAsset> findByObjectKey(MediaObjectKey objectKey);

    List<MediaAsset> findByObjectKeys(Collection<MediaObjectKey> objectKeys);

    /** Tout le catalogue, du plus ancien au plus récent (statistiques, orphelins, usage). */
    List<MediaAsset> findAll();
}
