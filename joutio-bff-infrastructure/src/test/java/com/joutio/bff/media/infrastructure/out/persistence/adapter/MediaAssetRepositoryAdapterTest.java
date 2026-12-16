package com.joutio.bff.media.infrastructure.out.persistence.adapter;

import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.infrastructure.out.persistence.entity.MediaAssetJpaEntity;
import com.joutio.bff.media.infrastructure.out.persistence.repository.MediaAssetJpaRepository;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MediaAssetRepositoryAdapterTest {

    private final MediaAssetJpaRepository repository = mock(MediaAssetJpaRepository.class);
    private final MediaAssetRepositoryAdapter adapter = new MediaAssetRepositoryAdapter(repository);

    @Test
    void deleting_a_player_rows_returns_the_objects_no_one_else_holds() {
        MediaAssetJpaEntity own = entity("uploads/own.jpg");
        MediaAssetJpaEntity shared = entity("uploads/shared.jpg");
        List<MediaAssetJpaEntity> assets = List.of(own, shared);
        when(repository.findByUploadedBy("user-1")).thenReturn(assets);
        when(repository.countByObjectKey("uploads/own.jpg")).thenReturn(0L);
        when(repository.countByObjectKey("uploads/shared.jpg")).thenReturn(1L);

        List<MediaObjectKey> orphans = adapter.deleteByUploader(new UserIdentifier("user-1"));

        verify(repository).deleteAll(assets);
        assertThat(orphans).containsExactly(new MediaObjectKey("uploads/own.jpg"));
    }

    private static MediaAssetJpaEntity entity(String objectKey) {
        MediaAssetJpaEntity entity = new MediaAssetJpaEntity();
        entity.setObjectKey(objectKey);
        entity.setUploadedBy("user-1");
        return entity;
    }
}
