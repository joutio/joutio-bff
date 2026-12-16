package com.joutio.bff.media.infrastructure.out.persistence.adapter;

import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
import com.joutio.bff.media.domain.model.MediaDigest;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.port.out.MediaAssetRepositoryPort;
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
public class MediaAssetRepositoryAdapter implements MediaAssetRepositoryPort {

    private final MediaAssetJpaRepository repository;

    public MediaAssetRepositoryAdapter(MediaAssetJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void save(MediaAssetSnapshot asset) {
        repository.save(MediaAssetJpaEntityMapper.toEntity(asset));
    }

    @Override
    public Optional<MediaAssetSnapshot> findById(MediaAssetIdentifier id) {
        return repository.findById(id.value()).map(MediaAssetJpaEntityMapper::toSnapshot);
    }

    @Override
    public Optional<MediaAssetSnapshot> findByDigestAndUploader(MediaDigest digest, UserIdentifier uploadedBy) {
        return repository.findBySha256AndUploadedBy(digest.value(), uploadedBy.value())
                .map(MediaAssetJpaEntityMapper::toSnapshot);
    }

    @Override
    public List<MediaAssetSnapshot> findByUploader(UserIdentifier uploadedBy) {
        return toSnapshots(repository.findByUploadedBy(uploadedBy.value()));
    }

    @Override
    public List<MediaAssetSnapshot> findByObjectKey(MediaObjectKey objectKey) {
        return toSnapshots(repository.findByObjectKey(objectKey.value()));
    }

    @Override
    public List<MediaAssetSnapshot> findByObjectKeys(Collection<MediaObjectKey> objectKeys) {
        List<String> keys = objectKeys.stream()
                .map(MediaObjectKey::value)
                .toList();
        return toSnapshots(repository.findByObjectKeyIn(keys));
    }

    @Override
    public List<MediaAssetSnapshot> findAll() {
        return toSnapshots(repository.findAllByOrderByCreatedAtAsc());
    }

    @Override
    public void delete(MediaAssetIdentifier id) {
        repository.deleteById(id.value());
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

    private static List<MediaAssetSnapshot> toSnapshots(List<MediaAssetJpaEntity> entities) {
        return entities.stream()
                .map(MediaAssetJpaEntityMapper::toSnapshot)
                .toList();
    }
}
