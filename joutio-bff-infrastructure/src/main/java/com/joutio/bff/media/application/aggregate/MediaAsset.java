package com.joutio.bff.media.application.aggregate;

import com.joutio.bff.media.domain.command.UploadMediaCommand;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.ImageDimensions;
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
 * auteur (LCEN/DSA, depuis le 2026-11-15 ; {@code null} pour un dépôt antérieur ou sans déclaration) est conservée
 * avec elle.
 */
public final class MediaAsset implements AggregateRoot<MediaAsset, MediaAssetIdentifier> {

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

    private MediaAsset(MediaAssetIdentifier id,
                       UserIdentifier uploadedBy,
                       MediaObjectKey objectKey,
                       MediaUrl url,
                       MediaFormat format,
                       long sizeBytes,
                       ImageDimensions dimensions,
                       MediaDigest digest,
                       Instant createdAt,
                       @Nullable MediaRightsDeclaration rightsDeclaration) {
        this.id = id;
        this.uploadedBy = uploadedBy;
        this.objectKey = objectKey;
        this.url = url;
        this.format = format;
        this.sizeBytes = sizeBytes;
        this.dimensions = dimensions;
        this.digest = digest;
        this.createdAt = createdAt;
        this.rightsDeclaration = rightsDeclaration;
    }

    /** Reçoit l'image normalisée d'un joueur : rangée sous la clé de son empreinte, servie à l'URL de cette clé. */
    public static MediaAsset upload(UploadMediaCommand command,
                                    MediaImage image,
                                    MediaPublicBase publicBase,
                                    Instant at) {
        MediaObjectKey objectKey = image.objectKey();
        return new MediaAsset(MediaAssetIdentifier.random(),
                command.uploadedBy(),
                objectKey,
                publicBase.urlOf(objectKey),
                image.format(),
                image.sizeBytes(),
                image.dimensions(),
                image.digest(),
                at,
                command.rightsDeclaration());
    }

    /** L'image telle qu'enregistrée. */
    public static MediaAsset restore(MediaAssetIdentifier id,
                                     UserIdentifier uploadedBy,
                                     MediaObjectKey objectKey,
                                     MediaUrl url,
                                     MediaFormat format,
                                     long sizeBytes,
                                     ImageDimensions dimensions,
                                     MediaDigest digest,
                                     Instant createdAt,
                                     @Nullable MediaRightsDeclaration rightsDeclaration) {
        return new MediaAsset(id,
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

    public UserIdentifier uploadedBy() {
        return uploadedBy;
    }

    public MediaObjectKey objectKey() {
        return objectKey;
    }

    public MediaUrl url() {
        return url;
    }

    public MediaFormat format() {
        return format;
    }

    public long sizeBytes() {
        return sizeBytes;
    }

    public ImageDimensions dimensions() {
        return dimensions;
    }

    public MediaDigest digest() {
        return digest;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public @Nullable MediaRightsDeclaration rightsDeclaration() {
        return rightsDeclaration;
    }
}
