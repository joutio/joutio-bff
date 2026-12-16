package com.joutio.bff.media.infrastructure.out.persistence.adapter;

import com.joutio.bff.media.application.aggregate.MediaAsset;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.MediaDigest;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.application.port.out.MediaAssets;
import com.joutio.bff.media.infrastructure.out.persistence.entity.MediaAssetJpaEntity;
import com.joutio.bff.media.infrastructure.out.persistence.mapper.MediaAssetJpaEntityMapper;
import com.joutio.bff.media.infrastructure.out.persistence.repository.MediaAssetJpaRepository;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Adaptateur JPA des images déposées. */
@Repository
@SecondaryAdapter
public class MediaAssetRepositoryAdapter implements MediaAssets {

    private final MediaAssetJpaRepository repository;

    public MediaAssetRepositoryAdapter(MediaAssetJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void save(MediaAsset asset) {
        repository.save(MediaAssetJpaEntityMapper.toEntity(asset));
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

    @Override
    public void delete(MediaAsset asset) {
        repository.deleteById(asset.getId().value());
    }

    @Override
    @Transactional
    public List<MediaObjectKey> deleteByUploader(UserIdentifier uploadedBy) {
        List<MediaAssetJpaEntity> assets = repository.findByUploadedBy(uploadedBy.value());
        repository.deleteAll(assets);
        List<String> objectKeys = assets.stream()
                .map(MediaAssetJpaEntity::getObjectKey)
                .distinct()
                .toList();
        return objectKeys.stream()
                .filter(objectKey -> repository.countByObjectKey(objectKey) == 0)
                .map(MediaObjectKey::new)
                .toList();
    }

    @Override
    @Transactional
    public long deleteByObjectKey(MediaObjectKey objectKey) {
        return repository.deleteByObjectKey(objectKey.value());
    }

    private static List<MediaAsset> toAggregates(List<MediaAssetJpaEntity> entities) {
        return entities.stream()
                .map(MediaAssetJpaEntityMapper::toAggregate)
                .toList();
    }
}
