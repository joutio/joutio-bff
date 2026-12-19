package com.joutio.bff.media.infrastructure.out.persistence.mapper;

import com.joutio.bff.media.application.aggregate.MediaAsset;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.ImageDimensions;
import com.joutio.bff.media.domain.model.MediaDigest;
import com.joutio.bff.media.domain.model.MediaFormat;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaRightsDeclaration;
import com.joutio.bff.media.infrastructure.out.persistence.entity.MediaAssetJpaEntity;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.model.MediaUrl;

/** Seule classe qui connaît à la fois l'image déposée et son entité ; {@code toEntity} remplit tous les champs. */
public final class MediaAssetJpaEntityMapper {

    private MediaAssetJpaEntityMapper() {
    }

    public static MediaAssetJpaEntity toEntity(MediaAsset asset) {
        MediaAssetJpaEntity entity = new MediaAssetJpaEntity();
        entity.setId(asset.getId().value());
        entity.setVersion(asset.version().orElse(null));
        entity.setObjectKey(asset.objectKey().value());
        entity.setUrl(asset.url().value());
        entity.setContentType(asset.format().contentType());
        entity.setSizeBytes(asset.sizeBytes());
        entity.setWidth(asset.dimensions().width());
        entity.setHeight(asset.dimensions().height());
        entity.setSha256(asset.digest().value());
        entity.setUploadedBy(asset.uploadedBy().value());
        entity.setCreatedAt(asset.createdAt());
        MediaRightsDeclaration declaration = asset.rightsDeclaration();
        if (declaration != null) {
            entity.setRightsDeclaredAt(declaration.declaredAt());
            entity.setTermsVersion(declaration.termsVersion());
            entity.setSourceNote(declaration.sourceNote());
        }
        return entity;
    }

    public static MediaAsset toAggregate(MediaAssetJpaEntity entity) {
        MediaRightsDeclaration declaration = null;
        if (entity.getRightsDeclaredAt() != null) {
            declaration = new MediaRightsDeclaration(entity.getRightsDeclaredAt(),
                    entity.getTermsVersion(),
                    entity.getSourceNote());
        }
        return MediaAsset.restore(new MediaAssetIdentifier(entity.getId()),
                entity.getVersion(),
                new UserIdentifier(entity.getUploadedBy()),
                new MediaObjectKey(entity.getObjectKey()),
                new MediaUrl(entity.getUrl()),
                MediaFormat.ofContentType(entity.getContentType()),
                entity.getSizeBytes(),
                new ImageDimensions(entity.getWidth(), entity.getHeight()),
                new MediaDigest(entity.getSha256()),
                entity.getCreatedAt(),
                declaration);
    }
}
