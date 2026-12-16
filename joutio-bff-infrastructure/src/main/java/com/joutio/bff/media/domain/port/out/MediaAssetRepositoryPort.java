package com.joutio.bff.media.domain.port.out;

import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
import com.joutio.bff.media.domain.model.MediaDigest;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Stockage des images déposées (table {@code media_asset}). */
@SecondaryPort
public interface MediaAssetRepositoryPort {

    void save(MediaAssetSnapshot asset);

    Optional<MediaAssetSnapshot> findById(MediaAssetIdentifier id);

    /** Déduplication : un même contenu n'est stocké qu'une fois par joueur. */
    Optional<MediaAssetSnapshot> findByDigestAndUploader(MediaDigest digest, UserIdentifier uploadedBy);

    /** Les images d'un joueur (quota, suppression du compte). */
    List<MediaAssetSnapshot> findByUploader(UserIdentifier uploadedBy);

    /** Les lignes qui partagent une clé d'objet (déduplication entre joueurs). */
    List<MediaAssetSnapshot> findByObjectKey(MediaObjectKey objectKey);

    List<MediaAssetSnapshot> findByObjectKeys(Collection<MediaObjectKey> objectKeys);

    /** Tout le catalogue, du plus ancien au plus récent (statistiques, orphelins, usage). */
    List<MediaAssetSnapshot> findAll();

    void delete(MediaAssetIdentifier id);

    /**
     * Supprime toutes les lignes d'un joueur, d'un bloc, et rend les clés d'objet que plus aucune ligne ne référence
     * (un objet partagé avec un autre compte reste référencé).
     */
    List<MediaObjectKey> deleteByUploader(UserIdentifier uploadedBy);

    /** Supprime toutes les lignes d'une clé d'objet et rend leur nombre. */
    long deleteByObjectKey(MediaObjectKey objectKey);
}
