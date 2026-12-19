package com.joutio.bff.media.infrastructure.out.persistence.adapter;

import com.joutio.bff.media.application.aggregate.MediaAsset;
import com.joutio.bff.media.domain.command.MediaAssetCommand.DeleteMediaAssetCommand;
import com.joutio.bff.media.infrastructure.out.persistence.entity.MediaAssetJpaEntity;
import com.joutio.bff.media.infrastructure.out.persistence.repository.MediaAssetJpaRepository;
import com.joutio.bff.shared.domain.exception.BffError;
import org.junit.jupiter.api.Test;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import static com.joutio.bff.media.domain.MediaFixtures.asset;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** L'enregistrement d'une image : écrite à sa version, retirée une fois supprimée, refusée si la version a changé. */
class MediaAssetRepositoryAdapterTest {

    private final MediaAssetJpaRepository repository = mock(MediaAssetJpaRepository.class);
    private final MediaAssetRepositoryAdapter adapter = new MediaAssetRepositoryAdapter(repository);

    @Test
    void an_image_is_written_at_the_version_it_was_read_with() {
        adapter.save(asset("uploads/a.jpg"));

        verify(repository).saveAndFlush(argThat(entity -> entity.getVersion() == 0L));
        verify(repository, never()).delete(any());
    }

    @Test
    void a_deleted_image_removes_its_row() {
        MediaAsset asset = asset("uploads/a.jpg");
        asset.handle(new DeleteMediaAssetCommand(asset.getId()));

        adapter.save(asset);

        verify(repository).delete(argThat(entity -> entity.getId().equals(asset.getId().value())));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void a_version_no_longer_current_is_refused() {
        when(repository.saveAndFlush(any(MediaAssetJpaEntity.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException(MediaAssetJpaEntity.class, "a"));

        assertThatThrownBy(() -> adapter.save(asset("uploads/a.jpg")))
                .is(problem(BffError.AGGREGATE_VERSION_CONFLICT));
    }
}
