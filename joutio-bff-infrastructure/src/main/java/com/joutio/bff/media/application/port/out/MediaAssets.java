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

/** Les images déposées (table {@code media_asset}). */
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

    void delete(MediaAsset asset);

    /**
     * Supprime toutes les lignes d'un joueur, d'un bloc, et rend les clés d'objet que plus aucune ligne ne référence
     * (un objet partagé avec un autre compte reste référencé).
     */
    List<MediaObjectKey> deleteByUploader(UserIdentifier uploadedBy);

    /** Supprime toutes les lignes d'une clé d'objet et rend leur nombre. */
    long deleteByObjectKey(MediaObjectKey objectKey);
}
