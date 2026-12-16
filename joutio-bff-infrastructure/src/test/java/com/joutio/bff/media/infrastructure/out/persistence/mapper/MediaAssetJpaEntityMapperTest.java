package com.joutio.bff.media.infrastructure.out.persistence.mapper;

import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
import com.joutio.bff.media.infrastructure.out.persistence.entity.MediaAssetJpaEntity;
import org.junit.jupiter.api.Test;

import static com.joutio.bff.media.domain.MediaFixtures.asset;
import static org.assertj.core.api.Assertions.assertThat;

class MediaAssetJpaEntityMapperTest {

    @Test
    void an_image_survives_the_round_trip_through_its_entity() {
        MediaAssetSnapshot asset = asset("uploads/a.jpg");

        MediaAssetJpaEntity entity = MediaAssetJpaEntityMapper.toEntity(asset);

        assertThat(entity.getContentType()).isEqualTo("image/jpeg");
        assertThat(entity.getUploadedBy()).isEqualTo("user-1");
        assertThat(MediaAssetJpaEntityMapper.toSnapshot(entity)).isEqualTo(asset);
    }

    @Test
    void an_image_without_rights_declaration_survives_the_round_trip() {
        MediaAssetSnapshot declared = asset("uploads/a.jpg");
        MediaAssetSnapshot undeclared = new MediaAssetSnapshot(declared.id(),
                declared.uploadedBy(),
                declared.objectKey(),
                declared.url(),
                declared.format(),
                declared.sizeBytes(),
                declared.dimensions(),
                declared.digest(),
                declared.createdAt(),
                null);

        MediaAssetJpaEntity entity = MediaAssetJpaEntityMapper.toEntity(undeclared);

        assertThat(entity.getRightsDeclaredAt()).isNull();
        assertThat(MediaAssetJpaEntityMapper.toSnapshot(entity)).isEqualTo(undeclared);
    }
}
