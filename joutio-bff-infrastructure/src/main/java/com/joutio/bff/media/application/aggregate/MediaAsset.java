package com.joutio.bff.media.application.aggregate;

import com.joutio.bff.media.domain.command.MediaAssetCommand.DeleteMediaAssetCommand;
import com.joutio.bff.media.domain.command.MediaAssetCommand.UploadMediaCommand;
import com.joutio.bff.media.domain.event.MediaAssetEvent;
import com.joutio.bff.media.domain.event.MediaAssetEvent.MediaAssetDeletedEvent;
import com.joutio.bff.media.domain.event.MediaAssetEvent.MediaUploadedEvent;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Une image déposée par un joueur, normalisée, rangée sous la clé de son empreinte et servie à l'URL de cette clé, avec
 * la déclaration de droits de son auteur. Elle ne change pas : elle est déposée, puis supprimée. Son contenu est posé
 * par l'événement de dépôt.
 */
public final class MediaAsset implements AggregateRoot<MediaAsset, MediaAssetIdentifier> {

    private final MediaAssetIdentifier id;
    private final @Nullable Long version;
    private UserIdentifier uploadedBy;
    private MediaObjectKey objectKey;
    private MediaUrl url;
    private MediaFormat format;
    private long sizeBytes;
    private ImageDimensions dimensions;
    private MediaDigest digest;
    private Instant createdAt;
    private @Nullable MediaRightsDeclaration rightsDeclaration;
    private boolean deleted;
    private final List<MediaAssetEvent> pendingEvents = new ArrayList<>();

    /** Une image pas encore déposée : son événement de dépôt en pose le contenu. */
    private MediaAsset(MediaAssetIdentifier id) {
        this.id = id;
        this.version = null;
    }

    private MediaAsset(MediaAssetIdentifier id,
                       long version,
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
        this.version = version;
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
    public static MediaAsset upload(UploadMediaCommand command, MediaImage image, MediaPublicBase publicBase) {
        MediaObjectKey objectKey = image.objectKey();
        MediaAsset asset = new MediaAsset(command.mediaId());
        asset.apply(new MediaUploadedEvent(command.mediaId(),
                command.uploadedBy(),
                objectKey,
                publicBase.urlOf(objectKey),
                image.format(),
                image.sizeBytes(),
                image.dimensions(),
                image.digest(),
                command.uploadedAt(),
                command.rightsDeclaration()));
        return asset;
    }

    /** L'image telle qu'enregistrée, à la version lue. */
    public static MediaAsset restore(MediaAssetIdentifier id,
                                     long version,
                                     UserIdentifier uploadedBy,
                                     MediaObjectKey objectKey,
                                     MediaUrl url,
                                     MediaFormat format,
                                     long sizeBytes,
                                     ImageDimensions dimensions,
                                     MediaDigest digest,
                                     Instant createdAt,
                                     @Nullable MediaRightsDeclaration rightsDeclaration) {
        return new MediaAsset(id, version, uploadedBy, objectKey, url, format, sizeBytes, dimensions, digest, createdAt,
                rightsDeclaration);
    }

    /** Supprime l'image ; déjà supprimée, rien ne change. */
    public void handle(DeleteMediaAssetCommand command) {
        if (deleted) {
            return;
        }
        apply(new MediaAssetDeletedEvent(id, objectKey));
    }

    private void apply(MediaAssetEvent event) {
        on(event);
        pendingEvents.add(event);
    }

    /** Seul endroit où l'état change : un cas par événement. */
    private void on(MediaAssetEvent event) {
        switch (event) {
            case MediaUploadedEvent uploaded -> {
                uploadedBy = uploaded.uploadedBy();
                objectKey = uploaded.objectKey();
                url = uploaded.url();
                format = uploaded.format();
                sizeBytes = uploaded.sizeBytes();
                dimensions = uploaded.dimensions();
                digest = uploaded.digest();
                createdAt = uploaded.uploadedAt();
                rightsDeclaration = uploaded.rightsDeclaration();
            }
            case MediaAssetDeletedEvent _ -> deleted = true;
        }
    }

    @Override
    public MediaAssetIdentifier getId() {
        return id;
    }

    public Optional<Long> version() {
        return Optional.ofNullable(version);
    }

    public List<MediaAssetEvent> pendingEvents() {
        return List.copyOf(pendingEvents);
    }

    /** Supprimée : son enregistrement retire la ligne. */
    public boolean deleted() {
        return deleted;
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
