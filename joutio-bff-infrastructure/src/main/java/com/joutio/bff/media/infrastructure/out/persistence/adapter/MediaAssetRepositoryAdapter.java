package com.joutio.bff.media.infrastructure.out.persistence.adapter;

import com.joutio.bff.media.application.aggregate.MediaAsset;
import com.joutio.bff.media.application.port.out.MediaAssets;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.MediaDigest;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.infrastructure.out.persistence.entity.MediaAssetJpaEntity;
import com.joutio.bff.media.infrastructure.out.persistence.mapper.MediaAssetJpaEntityMapper;
import com.joutio.bff.media.infrastructure.out.persistence.repository.MediaAssetJpaRepository;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Les images déposées en base ; la version JPA contrôle celle que l'image a été lue avec. */
@Repository
@SecondaryAdapter
public class MediaAssetRepositoryAdapter implements MediaAssets {

    private final MediaAssetJpaRepository repository;

    public MediaAssetRepositoryAdapter(MediaAssetJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void save(MediaAsset asset) {
        MediaAssetJpaEntity entity = MediaAssetJpaEntityMapper.toEntity(asset);
        try {
            if (asset.deleted()) {
                repository.delete(entity);
            } else {
                repository.saveAndFlush(entity);
            }
        } catch (OptimisticLockingFailureException conflict) {
            throw BffError.AGGREGATE_VERSION_CONFLICT.problem().with("mediaId", asset.getId().toString());
        }
    }

    @Override
    public Optional<MediaAsset> findById(MediaAssetIdentifier id) {
        return repository.findById(id.value()).map(MediaAssetJpaEntityMapper::toAggregate);
    }

    @Override
    public Optional<MediaAsset> findByDigestAndUploader(MediaDigest digest, UserIdentifier uploadedBy) {
        return repository.findBySha256AndUploadedBy(digest.value(), uploadedBy.value())
                .map(MediaAssetJpaEntityMapper::toAggregate);
    }

    @Override
    public List<MediaAsset> findByUploader(UserIdentifier uploadedBy) {
        return toAggregates(repository.findByUploadedBy(uploadedBy.value()));
    }

    @Override
    public List<MediaAsset> findByObjectKey(MediaObjectKey objectKey) {
        return toAggregates(repository.findByObjectKey(objectKey.value()));
    }

    @Override
    public List<MediaAsset> findByObjectKeys(Collection<MediaObjectKey> objectKeys) {
        List<String> keys = objectKeys.stream()
                .map(MediaObjectKey::value)
                .toList();
        return toAggregates(repository.findByObjectKeyIn(keys));
    }

    @Override
    public List<MediaAsset> findAll() {
        return toAggregates(repository.findAllByOrderByCreatedAtAsc());
    }

    private static List<MediaAsset> toAggregates(List<MediaAssetJpaEntity> entities) {
        return entities.stream()
                .map(MediaAssetJpaEntityMapper::toAggregate)
                .toList();
    }
}
