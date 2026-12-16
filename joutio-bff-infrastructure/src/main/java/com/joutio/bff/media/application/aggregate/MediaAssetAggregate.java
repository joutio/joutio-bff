package com.joutio.bff.media.application.aggregate;

import com.joutio.bff.media.domain.command.UploadMediaCommand;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.ImageDimensions;
import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
import com.joutio.bff.media.domain.model.MediaDigest;
import com.joutio.bff.media.domain.model.MediaFormat;
import com.joutio.bff.media.domain.model.MediaImage;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaPublicBase;
import com.joutio.bff.media.domain.model.MediaRightsDeclaration;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Image déposée par un joueur et stockée dans le bucket média ({@code joutio-media}) : sa clé d'objet dérive de
 * l'empreinte du contenu normalisé (déduplication), son URL publique est immuable, et la déclaration de droits de son
 * auteur (LCEN/DSA, depuis le 2026-11-15) est conservée avec elle.
 */
public final class MediaAssetAggregate implements AggregateRoot<MediaAssetAggregate, MediaAssetIdentifier> {

    private final MediaAssetIdentifier id;
    private final UserIdentifier uploadedBy;
    private final MediaObjectKey objectKey;
    private final MediaUrl url;
    private final MediaFormat format;
    private final long sizeBytes;
    private final ImageDimensions dimensions;
    private final MediaDigest digest;
    private final Instant createdAt;
    private final @Nullable MediaRightsDeclaration rightsDeclaration;

    private MediaAssetAggregate(MediaAssetSnapshot snapshot) {
        this.id = snapshot.id();
        this.uploadedBy = snapshot.uploadedBy();
        this.objectKey = snapshot.objectKey();
        this.url = snapshot.url();
        this.format = snapshot.format();
        this.sizeBytes = snapshot.sizeBytes();
        this.dimensions = snapshot.dimensions();
        this.digest = snapshot.digest();
        this.createdAt = snapshot.createdAt();
        this.rightsDeclaration = snapshot.rightsDeclaration();
    }

    /** Reçoit l'image normalisée d'un joueur : rangée sous la clé de son empreinte, servie à l'URL de cette clé. */
    public static MediaAssetAggregate upload(UploadMediaCommand command,
                                             MediaImage image,
                                             MediaPublicBase publicBase,
                                             Instant at) {
        MediaObjectKey objectKey = image.objectKey();
        MediaAssetSnapshot snapshot = new MediaAssetSnapshot(MediaAssetIdentifier.random(),
                command.uploadedBy(),
                objectKey,
                publicBase.urlOf(objectKey),
                image.format(),
                image.sizeBytes(),
                image.dimensions(),
                image.digest(),
                at,
                command.rightsDeclaration());
        return new MediaAssetAggregate(snapshot);
    }

    /** Recharge une image enregistrée. */
    public static MediaAssetAggregate from(MediaAssetSnapshot snapshot) {
        return new MediaAssetAggregate(snapshot);
    }

    /** L'état de l'image, tel que le stockage l'enregistre. */
    public MediaAssetSnapshot snapshot() {
        return new MediaAssetSnapshot(id,
                uploadedBy,
                objectKey,
                url,
                format,
                sizeBytes,
                dimensions,
                digest,
                createdAt,
                rightsDeclaration);
    }

    @Override
    public MediaAssetIdentifier getId() {
        return id;
    }

    public MediaObjectKey objectKey() {
        return objectKey;
    }
}
