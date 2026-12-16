package com.joutio.bff.media.application.port.out;

import com.joutio.bff.media.domain.model.MediaImage;
import com.joutio.bff.media.domain.model.MediaObjectCursor;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaObjectPage;
import com.joutio.bff.media.domain.model.MediaOrigin;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jspecify.annotations.Nullable;

/** Stockage objet (MinIO, compatible S3). Les objets sont immuables : même clé, même contenu. */
@SecondaryPort
public interface MediaStoragePort {

    /** Dépose une image normalisée sous sa clé. */
    void put(MediaObjectKey objectKey, MediaImage image);

    void delete(MediaObjectKey objectKey);

    /** Une page d'objets d'une origine ({@code null} : tout le bucket). */
    MediaObjectPage list(@Nullable MediaOrigin origin, @Nullable MediaObjectCursor cursor, int maxKeys);

    /** Indique si l'objet existe encore dans le bucket. */
    boolean exists(MediaObjectKey objectKey);
}
